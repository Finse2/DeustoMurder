"""Read-only capability reporting and temporary native GATT advertisement.
No Java, database, or Bless server required. Does not change radio settings.
"""
import asyncio
import contextlib
import os
import threading
import sys
import uuid
from types import SimpleNamespace
from ble_bridge import report_windows_adapter, start_winrt_advertising, enum_description

async def main():
    if sys.platform != 'win32':
        raise RuntimeError('This diagnostic is for Windows.')
    from winrt.windows.devices.bluetooth import BluetoothAdapter
    from winrt.windows.devices.bluetooth.genericattributeprofile import (
        GattServiceProvider, GattServiceProviderAdvertisingParameters,
        GattLocalCharacteristicParameters, GattCharacteristicProperties,
        GattProtectionLevel,
    )
    print("Native WinRT: detecting default adapter", flush=True)
    adapter = await asyncio.wait_for(BluetoothAdapter.get_default_async(), 8)
    if adapter is None:
        raise RuntimeError('No default Bluetooth adapter')
    await report_windows_adapter(adapter)
    if not adapter.is_peripheral_role_supported:
        raise RuntimeError('Peripheral role not supported')
    service_id = uuid.uuid4()
    print('Native WinRT test service:', service_id, flush=True)
    result = await asyncio.wait_for(GattServiceProvider.create_async(service_id), 8)
    print('GATT creation:', enum_description(result.error), flush=True)
    if int(result.error) != 0 or result.service_provider is None:
        raise RuntimeError('Native GATT service creation failed')
    provider = result.service_provider
    try:
        params = GattLocalCharacteristicParameters()
        params.characteristic_properties = GattCharacteristicProperties.READ
        params.read_protection_level = GattProtectionLevel.PLAIN
        print("Native WinRT: creating characteristic", flush=True)
        char = await asyncio.wait_for(provider.service.create_characteristic_async(uuid.uuid4(), params), 8)
        print('Characteristic creation:', enum_description(char.error), flush=True)
        if int(char.error) != 0:
            raise RuntimeError('Native GATT characteristic creation failed')
        server = SimpleNamespace(services={'probe': SimpleNamespace(service_provider=provider)}, _advertising=False)
        await start_winrt_advertising(server, GattServiceProviderAdvertisingParameters, timeout=15)
        await asyncio.sleep(2)
        status = int(provider.advertisement_status)
        print('Native final status:', status, flush=True)
        if status not in (2, 4):
            raise RuntimeError('Native advertisement did not remain active')
        print('PASS: native WinRT GATT advertising started without Bless or Java.', flush=True)
    finally:
        with contextlib.suppress(Exception):
            provider.stop_advertising()

if __name__ == '__main__':
    # Last-resort bound for this standalone probe only, even if a native
    # call stalls the Python event loop. The OS releases process resources.
    def watchdog():
        print('Native WinRT diagnostic exceeded 45 seconds; last logged stage identifies the stall.', file=sys.stderr, flush=True)
        os._exit(124)
    timer = threading.Timer(45, watchdog)
    timer.daemon = True
    timer.start()
    try:
        asyncio.run(main())
    finally:
        timer.cancel()
