# DeustoMurder Bluetooth BT3 — experimental cross-platform revision

Base: Git HEAD `b4a3add` plus the supplied latest `src.zip`. No commit or push.
The existing Wi-Fi/Ethernet path stays the default; Bluetooth uses a loopback-only game server.
The host configuration has one styled `JComboBox` for Wi-Fi / Bluetooth. The layout is a fixed single column. Existing network interface and port controls are disabled when Bluetooth is selected; they are not required in that mode.

## One-time setup (both computers)

Install 64-bit Python 3.12. Have Git on PATH on both computers.
Bluetooth uses `bleak==1.1.1` and the upstream Bless master branch (the published 0.3.0 release lacks the per-central request API) to access the OS-native BLE stack. The setup scripts create an isolated environment in `~/.deustomurder/ble-venv`, which Java detects automatically. No dependencies are required for Wi-Fi. The setup checks the callback API; the upstream branch is not pinned to a commit and can change. If an earlier setup was used, rerun it on both computers.

From the project root on macOS:
```zsh
bash tools/bluetooth/setup-macos.sh
```

From the project root in Windows PowerShell:
```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\bluetooth\setup-windows.ps1
```

You can alternatively specify a Python executable with `DEUSTOMURDER_BT_PYTHON` in the Java run configuration.
Turn on Bluetooth and grant Bluetooth permission to Python/Terminal/IntelliJ if macOS asks. No manual IP address, MAC address, RFCOMM channel or pairing is required by this BLE protocol.

## Play

1. Run `app.Main` on both machines with this same revision.
2. On either machine choose Host game. In Connection type select Bluetooth. Create the lobby and copy the usual invitation code, which now begins with `BT3:`.
3. Paste that code in the existing Join game invitation field on the other computer. Use a fresh code from the current host, not a BT1 or BT2 code.
4. Verify that both players appear, chat and play. Then repeat in the opposite direction.
5. For a strict Bluetooth-only test, disable Wi-Fi/unplug Ethernet after setting up the dependencies and transferring the invitation code.

## Transport

One BLE GATT service per lobby, two GATT characteristics, and up to four independent remote guest sessions keyed by the OS central ID. Each session has a dedicated TCP socket to the Java host. The game itself retains its existing four-player total lobby limit, including the host. Four bridge slots do not alter the gameplay capacity. The Java game serialization is unchanged. Byte streams use negotiated frame sizes, acknowledged writes and sequenced acknowledged reads. A closed slot is reusable. The host may be Windows or macOS; Windows hosting requires a Bluetooth adapter and driver that support BLE peripheral role. Wi-Fi can still be used with an unsupported adapter. The token is an access control mechanism, not end-to-end encryption; use trusted nearby devices.

## Diagnostics

The IntelliJ Run console shows `[Bluetooth]` logs from the helper. Send the full error output from both computers if a test fails. For macOS, check Settings > Privacy & Security > Bluetooth. On Windows, the helper reports explicitly if the adapter lacks peripheral role support. Radio throughput depends on negotiated ATT MTU and driver behavior; this is a turn-based-game prototype, not a high-throughput file transfer.

## Verified locally

The Java source compiles on OpenJDK 21. The invitation/loopback test and existing TCP lobby test verify the Java path. `python tools/bluetooth/test_ble_bridge.py` runs four simultaneous simulated GATT clients over four real local TCP connections, checks binary integrity, rejects a fifth guest and a wrong token, tests slot reuse, and checks minimum-MTU framing/retransmission. It does not access a Bluetooth radio.

Actual Windows/macOS Bluetooth discovery, permissions, interoperability, four physical devices, and the graphical appearance on those systems have not been verified here. No claim is made that the original WinError 10051 has been physically reproduced or resolved on your machines; the new transport avoids the RFCOMM code path that emitted it.
