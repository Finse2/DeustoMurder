#!/usr/bin/env python3
"""Protocol and loopback integration test; does not use a physical Bluetooth adapter."""
import asyncio
import contextlib
import io
import os
import sys
import types
from unittest.mock import patch
import ble_bridge as b

async def test():
    connections = set()
    async def echo(reader, writer):
        connections.add(writer)
        try:
            while data := await reader.read(8192):
                writer.write(data)
                await writer.drain()
        finally:
            connections.discard(writer)
            writer.close()
            with contextlib.suppress(Exception):
                await writer.wait_closed()
    server = await asyncio.start_server(echo, "127.0.0.1", 0)
    host = b.Host(server.sockets[0].getsockname()[1], bytes(range(16)))
    class Char:
        max_write_without_response_size = 180
        def __init__(self, uuid):
            self.uuid = uuid
    class Services:
        def get_characteristic(self, uid):
            return Char(uid)
    class Scanner:
        @staticmethod
        async def find_device_by_filter(*args, **kwargs):
            return object()
    class Client:
        counter = 0
        def __init__(self, device, **kwargs):
            Client.counter += 1
            self.cid = f"central-{Client.counter}"
            self.services = Services()
            self.is_connected = True
        async def __aenter__(self):
            return self
        async def __aexit__(self, *exc):
            self.is_connected = False
        async def write_gatt_char(self, char, data, response):
            assert char.uuid == b.RX and response
            host.write(self.cid, data)
            await asyncio.sleep(.001)
        async def read_gatt_char(self, char):
            assert char.uuid == b.TX
            await asyncio.sleep(.001)
            return host.read(self.cid, 183)
    mock = types.SimpleNamespace(BleakClient=Client, BleakScanner=Scanner)
    out = io.StringIO()
    tasks = []
    writers = []
    try:
        with patch.dict(sys.modules, {"bleak": mock}), contextlib.redirect_stdout(out):
            tasks = [asyncio.create_task(b.guest_mode("test", host.token)) for _ in range(4)]
            for _ in range(200):
                lines = [line for line in out.getvalue().splitlines() if line.startswith("READY ")]
                if len(lines) == 4:
                    break
                await asyncio.sleep(.025)
            assert len(lines) == 4, (out.getvalue(), [t.exception() if t.done() else None for t in tasks])
            assert len(host.peers) == 4 and len(connections) == 4
            # Fifth guest and a wrong token must be refused without opening a TCP socket.
            host.write("fifth", bytes([b.AUTH]) + host.token + (180).to_bytes(2, "big"))
            assert host.read("fifth", 183) == bytes([b.BUSY])
            host.write("invalid", bytes([b.AUTH]) + bytes(16) + (180).to_bytes(2, "big"))
            assert host.read("invalid", 183) == bytes([b.DENIED])
            async def roundtrip(index, port):
                reader, writer = await asyncio.open_connection("127.0.0.1", port)
                writers.append(writer)
                payload = bytes([index]) * 100 + os.urandom(16384)
                writer.write(payload)
                await writer.drain()
                assert await asyncio.wait_for(reader.readexactly(len(payload)), 30) == payload
            await asyncio.gather(*(roundtrip(i, int(line.split()[1])) for i, line in enumerate(lines)))
            # Disconnect and reuse one of the four slots.
            writers[0].close()
            await writers[0].wait_closed()
            await asyncio.sleep(.3)
            assert sum(not p.stop.is_set() for p in host.peers.values()) == 3
            host.write("replacement", bytes([b.AUTH]) + host.token + (20).to_bytes(2,"big"))
            for _ in range(100):
                r = host.read("replacement",23)
                if r[0] == b.READY:
                    break
                await asyncio.sleep(.01)
            assert r == bytes([b.READY,0,20])
            host.write("replacement", bytes([b.WRITE,0])+b"test")
            host.write("replacement", bytes([b.WRITE,0])+b"test")
            for _ in range(100):
                r = host.read("replacement",23)
                if r[0] == b.DATA:
                    break
                await asyncio.sleep(.01)
            assert r == bytes([b.DATA,0])+b"test"
            assert host.read("replacement",23) == r
            host.write("replacement", bytes([b.ACK,0]))
            assert host.read("replacement",23) == bytes([b.IDLE])
        print("PASS: four simultaneous guests, four real TCP streams, binary integrity, capacity, authentication, slot reuse, minimum MTU and retransmission.")
    finally:
        for writer in writers:
            writer.close()
        for task in tasks:
            task.cancel()
        await asyncio.gather(*tasks, return_exceptions=True)
        host.close()
        server.close()
        await server.wait_closed()

if __name__ == "__main__":
    asyncio.run(test())
