"""One RFCOMM connection bridged to a local TCP socket; standard Python 3."""
import socket
import sys
import threading
import contextlib

def relay(left, right):
    done = threading.Event()
    errors = []
    def pump(source, destination):
        try:
            while not done.is_set():
                data = source.recv(65536)
                if not data:
                    break
                destination.sendall(data)
        except OSError as error:
            if not done.is_set():
                errors.append(str(error))
        finally:
            done.set()
            for sock in (source, destination):
                with contextlib.suppress(OSError):
                    sock.shutdown(socket.SHUT_RDWR)

    workers = [threading.Thread(target=pump, args=pair, daemon=True)
               for pair in ((left, right), (right, left))]
    for worker in workers:
        worker.start()
    done.wait()
    for worker in workers:
        worker.join(timeout=3)
    if errors:
        print("Relay ended:", errors[0], file=sys.stderr, flush=True)

def main():
    if len(sys.argv) != 4:
        raise ValueError("Expected Bluetooth address, RFCOMM channel, invitation token")
    address, channel, token = sys.argv[1:]
    if not hasattr(socket, "AF_BLUETOOTH") or not hasattr(socket, "BTPROTO_RFCOMM"):
        raise RuntimeError("Python does not support Windows Bluetooth sockets. Install current official CPython.")
    # Authenticate before exposing a loopback listener to the Java client.
    with socket.socket(socket.AF_BLUETOOTH, socket.SOCK_STREAM, socket.BTPROTO_RFCOMM) as bt:
        bt.settimeout(25)
        print("Connecting to RFCOMM channel", channel, file=sys.stderr, flush=True)
        bt.connect((address, int(channel)))
        bt.sendall(token.encode("ascii"))
        if bt.recv(1) != b"\x06":
            raise RuntimeError("Bluetooth invitation rejected or host not ready")
        bt.settimeout(None)
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as listener:
            listener.bind(("127.0.0.1", 0))
            listener.listen(1)
            listener.settimeout(20)
            print("READY", listener.getsockname()[1], flush=True)
            client, _ = listener.accept()
            with client:
                relay(client, bt)

if __name__ == "__main__":
    try:
        main()
    except (OSError, RuntimeError, ValueError) as error:
        print(f"Bluetooth guest failed: {error}", file=sys.stderr, flush=True)
        sys.exit(1)
