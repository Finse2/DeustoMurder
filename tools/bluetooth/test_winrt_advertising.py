"""Simulate WinRT 3.x/4.x API shapes and advertising status; no physical radio."""
import asyncio
import unittest
from types import SimpleNamespace
from ble_bridge import start_winrt_advertising, report_windows_adapter

class Params:
    is_connectable = False
    is_discoverable = False

class Provider3:
    def __init__(self, status=2):
        self.advertisement_status = status
        self.calls = []
    def start_advertising(self):
        raise AssertionError('Wrong overload')
    def start_advertising_with_parameters(self, params):
        assert params.is_connectable and params.is_discoverable
        self.calls.append(params)

class Provider4:
    advertisement_status = 2
    def start_advertising(self, params):
        assert params.is_connectable and params.is_discoverable
        self.params = params

class EventProvider(Provider3):
    def __init__(self, delay=False):
        super().__init__(3)
        self.delay = delay
        self.removed = False
    def add_advertisement_status_changed(self, cb):
        self.cb = cb
        return 123
    def remove_advertisement_status_changed(self, token):
        assert token == 123
        self.removed = True
    def start_advertising_with_parameters(self, params):
        super().start_advertising_with_parameters(params)
        args = SimpleNamespace(status=3, error=2)
        if self.delay:
            asyncio.get_running_loop().call_later(.1, self.cb, self, args)
        else:
            self.cb(self, args)

class Tests(unittest.IsolatedAsyncioTestCase):
    def server(self, provider):
        return SimpleNamespace(services={'service': SimpleNamespace(service_provider=provider)}, _advertising=False)
    async def test_adapter_report_never_queries_radio(self):
        class Adapter:
            is_low_energy_supported = True
            is_central_role_supported = True
            is_peripheral_role_supported = True
            def get_radio_async(self):
                raise AssertionError('Radio query must not occur in startup')
        await asyncio.wait_for(report_windows_adapter(Adapter()), 1)
    async def test_v3(self):
        p = Provider3(); s = self.server(p)
        await start_winrt_advertising(s, Params)
        self.assertEqual(len(p.calls), 1); self.assertTrue(s._advertising)
    async def test_v4(self):
        p = Provider4(); s = self.server(p)
        await start_winrt_advertising(s, Params)
        self.assertTrue(s._advertising); self.assertTrue(p.params.is_connectable)
    async def test_partial(self):
        s = self.server(Provider3(4))
        await start_winrt_advertising(s, Params)
        self.assertTrue(s._advertising)
    async def test_aborted(self):
        s = self.server(Provider3(3))
        with self.assertRaises(RuntimeError): await start_winrt_advertising(s, Params)
        self.assertFalse(s._advertising)
    async def test_native_error_event(self):
        p = EventProvider()
        with self.assertRaisesRegex(RuntimeError, r"2 \(ResourceInUse\)"):
            await start_winrt_advertising(self.server(p), Params)
        self.assertTrue(p.removed)
    async def test_delayed_native_error(self):
        p = EventProvider(delay=True)
        with self.assertRaisesRegex(RuntimeError, "ResourceInUse"):
            await start_winrt_advertising(self.server(p), Params)
        self.assertTrue(p.removed)
    async def test_timeout(self):
        s = self.server(Provider3(0))
        with self.assertRaises(TimeoutError): await start_winrt_advertising(s, Params, timeout=.01)
        self.assertFalse(s._advertising)
    async def test_delayed(self):
        p = Provider3(0); s = self.server(p)
        asyncio.get_running_loop().call_later(.01, setattr, p, 'advertisement_status', 2)
        await start_winrt_advertising(s, Params, timeout=1)
        self.assertTrue(s._advertising)
    async def test_no_services(self):
        with self.assertRaises(RuntimeError):
            await start_winrt_advertising(SimpleNamespace(services={}), Params)

if __name__ == '__main__': unittest.main()
