#!/usr/bin/env python3
"""Symmetric BLE-to-loopback TCP bridge (Windows/macOS), protocol BT3.
The GATT service is shared; each central gets its own authenticated TCP stream.
No RFCOMM channel, MAC address, Wi-Fi interface or internet transport is used.
"""
import asyncio
import contextlib
import hmac
import inspect
import logging
import select
import socket
import sys
import threading
import time
import traceback
import uuid

# WinRT callbacks require a multithreaded COM apartment.
if sys.platform == "win32":
    sys.coinit_flags = 0

RX = "ab5d0002-4a2d-4c28-9c38-2c56b7a31f01"
TX = "ab5d0003-4a2d-4c28-9c38-2c56b7a31f01"
AUTH, WRITE, ACK, CLOSE = 16, 17, 18, 19
IDLE, DATA, EOF, READY, DENIED, BUSY, WAIT = range(7)
MAX_GUESTS = 4
MAX_FRAME = 180
MAX_BUFFER = 1024 * 1024
SESSION_TIMEOUT = 90

def log(*args):
    print(*args, file=sys.stderr, flush=True)

class Peer:
    """One bounded, independent bidirectional byte stream."""
    def __init__(self, port, frame, start=True):
        self.lock = threading.RLock()
        self.port = port
        self.frame = frame
        self.incoming = bytearray()
        self.outgoing = bytearray()
        self.pending = b""
        self.tx_seq = self.rx_seq = 0
        self.status = WAIT
        self.ready_sent = False
        self.last = time.monotonic()
        self.stop = threading.Event()
        if start:
            threading.Thread(target=self.worker, daemon=True).start()

    def close(self):
        with self.lock:
            self.stop.set()
            self.status = EOF

    def worker(self):
        try:
            with socket.create_connection(("127.0.0.1", self.port), timeout=5) as conn:
                conn.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
                conn.setblocking(False)
                with self.lock:
                    if self.stop.is_set():
                        return
                    self.status = READY
                while not self.stop.is_set():
                    with self.lock:
                        to_send = bytes(self.incoming[:65536])
                        can_read = len(self.outgoing) < MAX_BUFFER - 65536
                    readable, writable, _ = select.select(
                        [conn] if can_read else [], [conn] if to_send else [], [], .05
                    ) if can_read or to_send else ([], [], [])
                    if not can_read and not to_send:
                        self.stop.wait(.05)
                    if writable:
                        try:
                            n = conn.send(to_send)
                            with self.lock:
                                del self.incoming[:n]
                        except BlockingIOError:
                            pass
                    if readable:
                        try:
                            block = conn.recv(65536)
                        except BlockingIOError:
                            continue
                        if not block:
                            break
                        with self.lock:
                            self.outgoing.extend(block)
        except OSError as exc:
            log("Local TCP stream ended:", exc)
        finally:
            self.close()

    def receive(self, frame):
        with self.lock:
            self.last = time.monotonic()
            if frame[0] == CLOSE:
                self.close()
            elif self.status in (READY, EOF):
                if frame[0] == ACK and len(frame) == 2:
                    if self.pending and frame[1] == self.tx_seq:
                        del self.outgoing[:len(self.pending)-2]
                        self.pending = b""
                        self.tx_seq ^= 1
                elif frame[0] == WRITE and 3 <= len(frame) <= self.frame and self.status == READY:
                    if frame[1] == self.rx_seq:
                        if len(self.incoming) + len(frame)-2 > MAX_BUFFER:
                            self.close()
                            return
                        self.incoming.extend(frame[2:])
                        self.rx_seq ^= 1
                    # Repeated sequence is a retransmission, not new TCP bytes.
                else:
                    self.close()

    def read(self, mtu):
        with self.lock:
            self.last = time.monotonic()
            if self.status == WAIT:
                return bytes([WAIT])
            if not self.ready_sent and self.status == READY:
                self.ready_sent = True
                self.frame = min(self.frame, max(20, mtu - 3))
                return bytes([READY]) + self.frame.to_bytes(2, "big")
            if not self.pending and self.outgoing:
                # Stay within the negotiated ATT payload; no long reads.
                limit = min(self.frame, max(20, mtu - 3))
                self.pending = bytes([DATA, self.tx_seq]) + bytes(self.outgoing[:limit-2])
            if self.pending:
                return self.pending
            return bytes([EOF if self.status == EOF else IDLE])

class Host:
    def __init__(self, port, token, peer_factory=Peer):
        self.port, self.token = port, token
        self.lock = threading.RLock()
        self.peers = {}
        self.rejections = {}
        self.peer_factory = peer_factory

    def sweep(self):
        now = time.monotonic()
        with self.lock:
            for cid, peer in list(self.peers.items()):
                if now - peer.last > SESSION_TIMEOUT:
                    peer.close()
                    del self.peers[cid]
            for cid, (_, stamp) in list(self.rejections.items()):
                if now - stamp > SESSION_TIMEOUT:
                    del self.rejections[cid]

    def write(self, cid, frame):
        if not cid or not frame:
            return
        with self.lock:
            if frame[0] == AUTH:
                if len(frame) != 19 or not hmac.compare_digest(frame[1:17], self.token):
                    self.rejections[cid] = (DENIED, time.monotonic())
                    return
                self.rejections.pop(cid, None)
                previous = self.peers.get(cid)
                if previous:
                    previous.close()
                    del self.peers[cid]
                # Closed sessions no longer occupy a guest slot.
                active = sum(not peer.stop.is_set() for peer in self.peers.values())
                if active >= MAX_GUESTS:
                    self.rejections[cid] = (BUSY, time.monotonic())
                    return
                size = max(20, min(MAX_FRAME, int.from_bytes(frame[17:19], "big")))
                self.peers[cid] = self.peer_factory(self.port, size)
                log("Guest slot allocated:", active + 1, "/", MAX_GUESTS)
                return
            peer = self.peers.get(cid)
            if peer:
                peer.receive(frame)
                if frame[0] == CLOSE:
                    del self.peers[cid]

    def read(self, cid, mtu):
        with self.lock:
            if cid in self.rejections:
                return bytes([self.rejections[cid][0]])
            peer = self.peers.get(cid)
            return peer.read(mtu) if peer else bytes([DENIED])

    def close(self):
        with self.lock:
            for peer in self.peers.values():
                peer.close()

def create_ble_server(server_type, **kwargs):
    """Avoid opening the legacy Win32 rename adapter for normal WinRT hosting.

    Bless 0.3.0 eagerly constructs BLEAdapter even with name_overwrite=False.
    GATT advertising itself uses the WinRT service provider, not that adapter.
    Keep the real adapter available lazily if name changes are ever requested.
    """
    if sys.platform != "win32":
        return server_type(**kwargs)
    from bless.backends.winrt import server as backend
    if server_type is not backend.BlessServerWinRT:
        return server_type(**kwargs)
    original = backend.BLEAdapter

    class LazyRenameAdapter:
        def __init__(self):
            self.delegate = None

        def set_local_name(self, local_name):
            if self.delegate is None:
                self.delegate = original()
            self.delegate.set_local_name(local_name)

    # The helper is a separate process and construction is synchronous.
    backend.BLEAdapter = LazyRenameAdapter
    try:
        return server_type(name_overwrite=False, **kwargs)
    finally:
        backend.BLEAdapter = original

def enum_description(value):
    return f"{getattr(value, 'name', str(value))} ({int(value)})"

BLUETOOTH_ERRORS = {
    0: "Success", 1: "RadioNotAvailable", 2: "ResourceInUse",
    3: "DeviceNotConnected", 4: "OtherError", 5: "DisabledByPolicy",
    6: "NotSupported", 7: "DisabledByUser", 8: "ConsentRequired",
    9: "TransportNotSupported",
}

async def start_winrt_advertising(server, parameters_type, timeout=18):
    """Use the explicit overload and capture the native BluetoothError event."""
    providers = []
    subscriptions = []
    errors = {}
    lock = threading.Lock()

    def make_callback(index):
        def changed(sender, args):
            try:
                status = int(args.status)
                error = int(args.error)
                name = BLUETOOTH_ERRORS.get(error, "Unknown")
                with lock:
                    errors[index] = (status, error, name)
                log(f"WinRT event: service={index}, status={status}, error={error} ({name})")
            except Exception as exc:
                log("WinRT event could not be decoded:", repr(exc))
        return changed

    try:
        for index, service in enumerate(server.services.values()):
            provider = service.service_provider
            if provider is None:
                raise RuntimeError("WinRT GATT service provider is missing.")
            callback = make_callback(index)
            if hasattr(provider, "add_advertisement_status_changed"):
                token = provider.add_advertisement_status_changed(callback)
                subscriptions.append((provider, token, callback))
            else:
                log("WinRT event API not available; exact error unavailable.")
            params = parameters_type()
            params.is_discoverable = True
            params.is_connectable = True
            start = getattr(provider, "start_advertising_with_parameters", None)
            if callable(start):
                log("WinRT advertising: start_advertising_with_parameters")
                start(params)
            else:
                log("WinRT advertising: start_advertising(parameters)")
                provider.start_advertising(params)
            providers.append(provider)
        if not providers:
            raise RuntimeError("No WinRT GATT services to advertise.")
        loop = asyncio.get_running_loop()
        deadline = loop.time() + timeout
        previous = None
        while True:
            statuses = tuple(int(p.advertisement_status) for p in providers)
            if statuses != previous:
                log("WinRT advertising status:", statuses)
                previous = statuses
            if 3 in statuses:  # Aborted; event may arrive after property changes.
                grace = min(deadline, loop.time() + 1.0)
                while True:
                    with lock:
                        details = [f"service={i}: {e[1]} ({e[2]})" for i, e in errors.items()
                                   if e[0] == 3 and e[1] != 0]
                    if details or loop.time() >= grace:
                        break
                    await asyncio.sleep(.05)
                detail = "; ".join(details) or "No native error event received"
                raise RuntimeError(f"Windows aborted GATT advertising: {detail}")
            if all(status in (2, 4) for status in statuses):
                if 4 in statuses:
                    log("Warning: Windows advertising omitted some data; verify guest discovery.")
                server._advertising = True
                return
            if loop.time() >= deadline:
                raise TimeoutError(f"Windows GATT advertising did not start: {statuses}")
            await asyncio.sleep(.1)
    finally:
        for provider, token, callback in subscriptions:
            with contextlib.suppress(Exception):
                provider.remove_advertisement_status_changed(token)

async def report_windows_adapter(adapter):
    from importlib.metadata import version, PackageNotFoundError
    for package in ("bless", "bleak", "winrt-runtime", "winrt-Windows.Devices.Bluetooth.GenericAttributeProfile"):
        try:
            log(f"BLE package: {package}={version(package)}")
        except PackageNotFoundError:
            log(f"BLE package metadata missing: {package}")
    log("BLE adapter:", "LE", adapter.is_low_energy_supported,
        "central", adapter.is_central_role_supported,
        "peripheral", adapter.is_peripheral_role_supported)
    # Optional radio information is not needed to create or advertise a GATT
    # service. On some Windows systems get_radio_async() never completes.
    # Do not call it in the host or native diagnostic startup path.
    log("BLE radio query skipped (not required for GATT hosting).")

async def host_mode(port, token, service):
    try:
        from bless import BlessServer, GATTCharacteristicProperties as P, GATTAttributePermissions as A
        from bless.backends.request import BlessGATTRequest
    except ImportError as exc:
        raise RuntimeError("BLE dependencies missing. Run the Bluetooth setup script.") from exc
    if "primary" not in inspect.signature(BlessServer.add_new_service).parameters:
        raise RuntimeError("Incompatible Bless release. Rerun the Bluetooth setup script.")
    if sys.platform == "win32":
        # Explicit capability check: the host radio must support peripheral mode.
        from winrt.windows.devices.bluetooth import BluetoothAdapter
        log("BLE startup: checking Windows adapter (main dbf5a92 patch)")
        adapter = await asyncio.wait_for(BluetoothAdapter.get_default_async(), 8)
        if adapter is None or not adapter.is_peripheral_role_supported:
            raise RuntimeError("This Windows Bluetooth adapter/driver does not support BLE peripheral (host) mode.")
        await report_windows_adapter(adapter)
    logging.getLogger("bless").setLevel(logging.WARNING)
    host = Host(port, token)
    def write_cb(characteristic, value, request):
        host.write(str(request.central_id) if request.central_id else "", bytes(value))
    def read_cb(characteristic, request):
        return bytearray(host.read(str(request.central_id) if request.central_id else "",
                                   int(request.mtu or 23)))
    log("BLE startup: constructing server")
    server = create_ble_server(BlessServer, name="Deusto", loop=asyncio.get_running_loop(),
                               on_read=read_cb, on_write=write_cb)
    try:
        log("BLE startup: creating GATT service")
        await asyncio.wait_for(server.add_new_service(service, primary=True), 8 if sys.platform == "win32" else None)
        log("BLE startup: creating RX characteristic")
        await asyncio.wait_for(server.add_new_characteristic(service, RX, P.write | P.write_without_response, None, A.writable), 8 if sys.platform == "win32" else None)
        log("BLE startup: creating TX characteristic")
        await asyncio.wait_for(server.add_new_characteristic(service, TX, P.read, None, A.readable), 8 if sys.platform == "win32" else None)
        log("BLE startup: starting advertisement")
        # Keep the 128-bit service UUID in the macOS advertisement.
        if sys.platform == "win32":
            from winrt.windows.devices.bluetooth.genericattributeprofile import (
                GattServiceProviderAdvertisingParameters,
            )
            await start_winrt_advertising(server, GattServiceProviderAdvertisingParameters)
        else:
            result = await asyncio.wait_for(server.start(prioritize_local_name=False), 35)
            if result is False or not await server.is_advertising():
                raise RuntimeError("Bluetooth service could not start advertising.")
        print("READY", service, flush=True)
        log("BLE advertising; up to four independent guests.")
        while True:
            await asyncio.sleep(1)
            host.sweep()
    finally:
        host.close()
        with contextlib.suppress(Exception):
            await asyncio.wait_for(server.stop(), 3)

async def guest_mode(service, token):
    from bleak import BleakClient, BleakScanner
    log("Searching for BLE lobby service", service)
    device = await BleakScanner.find_device_by_filter(
        lambda dev, adv: service.lower() in [x.lower() for x in adv.service_uuids],
        timeout=30, service_uuids=[service])
    if device is None:
        raise RuntimeError("Lobby not advertised. Enable Bluetooth and allow permissions on both computers.")
    log("Found lobby; connecting via BLE GATT")
    async with BleakClient(device, timeout=25) as client:
        rx = client.services.get_characteristic(RX)
        tx = client.services.get_characteristic(TX)
        if rx is None or tx is None:
            raise RuntimeError("Wrong BLE protocol/service. Update both computers.")
        async def send(frame):
            await asyncio.wait_for(client.write_gatt_char(rx, frame, response=True), 12)
        async def read():
            options = {"use_cached": False} if sys.platform == "win32" else {}
            return bytes(await asyncio.wait_for(client.read_gatt_char(tx, **options), 12))
        # The short auth frame works even at the minimum ATT MTU.
        size = min(MAX_FRAME, max(20, rx.max_write_without_response_size))
        await send(bytes([AUTH]) + token + size.to_bytes(2, "big"))
        deadline = time.monotonic() + 10
        while True:
            status = await read()
            if status and status[0] == READY and len(status) == 3:
                size = min(size, int.from_bytes(status[1:], "big"))
                if not 20 <= size <= MAX_FRAME:
                    raise RuntimeError("Invalid negotiated BLE frame size")
                break
            if status and status[0] == BUSY:
                raise RuntimeError("All four Bluetooth guest slots are occupied.")
            if status and status[0] in (DENIED, EOF):
                raise RuntimeError("Invitation rejected or Java host unavailable.")
            if time.monotonic() > deadline:
                raise RuntimeError("Bluetooth authentication timed out.")
            await asyncio.sleep(.08)
        log("Bluetooth authenticated, frame size:", size)
        loop = asyncio.get_running_loop()
        connection = loop.create_future()
        def accept(reader, writer):
            if connection.done():
                writer.close()
            else:
                connection.set_result((reader, writer))
        listener = await asyncio.start_server(accept, "127.0.0.1", 0)
        writer = None
        task = None
        try:
            print("READY", listener.sockets[0].getsockname()[1], flush=True)
            reader, writer = await asyncio.wait_for(connection, 30)
            listener.close()
            task = asyncio.create_task(reader.read(16384))
            outbound = b""
            tx_seq = rx_seq = 0
            while client.is_connected:
                active = False
                if task.done() and not outbound:
                    outbound = task.result()
                    if not outbound:
                        return
                    task = asyncio.create_task(reader.read(16384))
                if outbound:
                    chunk, outbound = outbound[:size-2], outbound[size-2:]
                    await send(bytes([WRITE, tx_seq]) + chunk)
                    tx_seq ^= 1
                    active = True
                frame = await read()
                if not frame:
                    raise RuntimeError("Empty BLE frame")
                if frame[0] == DATA and len(frame) >= 3:
                    if frame[1] == rx_seq:
                        writer.write(frame[2:])
                        await writer.drain()
                        rx_seq ^= 1
                    await send(bytes([ACK, frame[1]]))
                    active = True
                elif frame[0] == EOF:
                    return
                elif frame[0] != IDLE:
                    raise RuntimeError("Bluetooth session closed or rejected")
                if not active:
                    await asyncio.sleep(.025)
            raise RuntimeError("Bluetooth link disconnected")
        finally:
            if task:
                task.cancel()
                with contextlib.suppress(asyncio.CancelledError, Exception):
                    await task
            if client.is_connected:
                with contextlib.suppress(Exception):
                    await send(bytes([CLOSE]))
            if writer:
                writer.close()
                with contextlib.suppress(Exception):
                    await writer.wait_closed()
            listener.close()
            await listener.wait_closed()

async def main():
    if len(sys.argv) not in (4, 5):
        raise ValueError("Usage: ble_bridge.py host PORT TOKEN SERVICE | guest SERVICE TOKEN")
    if sys.argv[1] == "host" and len(sys.argv) == 5:
        port, token, service = int(sys.argv[2]), bytes.fromhex(sys.argv[3]), str(uuid.UUID(sys.argv[4]))
        if not 1 <= port <= 65535 or len(token) != 16:
            raise ValueError("Invalid host arguments")
        await host_mode(port, token, service)
    elif sys.argv[1] == "guest" and len(sys.argv) == 4:
        service, token = str(uuid.UUID(sys.argv[2])), bytes.fromhex(sys.argv[3])
        if len(token) != 16:
            raise ValueError("Invalid invitation")
        await guest_mode(service, token)
    else:
        raise ValueError("Invalid role")

if __name__ == "__main__":
    logging.getLogger("bless").setLevel(logging.WARNING)
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        pass
    except Exception as exc:
        traceback.print_exc(file=sys.stderr)
        log("Bluetooth bridge failed:", repr(exc))
        sys.exit(1)
