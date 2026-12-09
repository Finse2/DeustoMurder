#!/usr/bin/env python3
"""Check BT3 runtime dependencies without opening a Bluetooth adapter."""
import inspect
import sys
from importlib.metadata import version

if sys.platform == "win32":
    sys.coinit_flags = 0

def check():
    from bless import BlessServer, GATTCharacteristicProperties, GATTAttributePermissions
    from bless.backends.request import BlessGATTRequest
    from bleak import BleakClient, BleakScanner

    if "primary" not in inspect.signature(BlessServer.add_new_service).parameters:
        raise RuntimeError("Incompatible Bless version (missing primary parameter)")
    if version("bleak") != "1.1.1":
        raise RuntimeError("Expected bleak 1.1.1")
    if sys.platform == "win32":
        from winrt.windows.devices.bluetooth import BluetoothAdapter

if __name__ == "__main__":
    try:
        check()
    except Exception as exc:
        print(f"Bluetooth requirements missing or incompatible: {exc}", file=sys.stderr)
        sys.exit(1)
    print("Bluetooth dependencies OK")
