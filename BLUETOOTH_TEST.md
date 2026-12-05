# Experimental Bluetooth multiplayer

Base: Git HEAD `b4a3add` plus the supplied current `src.zip` (including the local AchievementManager.java change).
No Git history or build output is included in this distribution. Existing resources and tracked files are retained.

## Supported test configuration

- Host: macOS, with Bluetooth Classic/RFCOMM available.
- Guest: Windows, with Bluetooth Classic/RFCOMM available.
- One remote Bluetooth guest at a time; the Mac host uses local TCP.
- Existing Wi-Fi/Ethernet mode is the default and does not launch any Bluetooth helper.

## Before opening the game

Mac: install Apple Command Line Tools if needed:
```
xcode-select --install
xcrun clang --version
```
Windows: install official CPython 3.12 or newer, with `py` launcher or `python` on PATH. Check in PowerShell:
```
py -3 -c "import socket; print(hasattr(socket, 'AF_BLUETOOTH'), hasattr(socket, 'BTPROTO_RFCOMM'))"
```
Both values should be True. No pip dependencies.
The usual project Java, rqlite and IDE setup are still required. Open the project as usual and run `app.Main`.
Enable Bluetooth on both computers and try to pair them through system settings. Accept Bluetooth permission prompts.

## Test

1. On the Mac choose Host game. Keep the existing hostname and port fields (port 0 also works).
2. Move the new Connection Type slider from Wi-Fi to Bluetooth. Create the lobby.
3. Copy the invitation using the existing Copy invite code button. It begins with `BT1:`.
4. Transfer it to the Acer (e.g. USB or a message before disabling Wi-Fi).
5. Disable Wi-Fi and unplug Ethernet on both machines, leaving Bluetooth enabled.
6. On Windows choose Join game, use the existing invitation-code mode and paste the full code. Do not select manual IP entry.
7. Verify that both players appear in the lobby; start a match and try sending a chat message.

Bluetooth mode starts a loopback-only Java TCP server on the Mac. The native helper publishes an RFCOMM service, receives a per-lobby invitation token, then relays raw bytes to TCP. The Windows helper connects directly by Bluetooth address/channel and exposes a temporary local TCP listener to Java. Wi-Fi still uses the original TCP connection and invitation encoding.

## Troubleshooting

- The macOS helper is compiled on first use and cached in `~/.deustomurder/bluetooth/`. Compilation output: `~/.deustomurder/bluetooth/build.log`.
- If macOS cannot read the controller address, inspect `system_profiler SPBluetoothDataType`. If it provides the actual local Bluetooth Classic address, set `DEUSTOMURDER_BT_MAC` in the environment of the Java process (e.g. IntelliJ Run Configuration environment variables), or use VM option `-Ddeustomurder.bluetooth.mac=AA:BB:CC:DD:EE:FF`. Do not enter a Wi-Fi address.
- Check macOS Settings > Privacy & Security > Bluetooth for any denied permissions; enable Bluetooth in Windows.
- If the Python launcher is missing, verify `py -3 --version` or `python --version` in PowerShell.
- If the connection fails, send the complete IntelliJ console output from both computers, the exact error dialog and Mac build.log if present. Do not share the invitation token publicly.
- Host must remain on the Mac in this version. Bluetooth mode does not silently fall back to Wi-Fi.
- The Bluetooth invitation token restricts access but is not end-to-end cryptographic transport encryption. Test only with trusted devices.

## Verification performed in Linux

- Compiled all 376 Java source files with OpenJDK 21.
- Existing `mockClasses.testing.LobbyNetworkTest`: PASS.
- New `mockClasses.testing.BluetoothTransportTest`: PASS (invitation validation/round-trip, original Wi-Fi code, state reset and loopback server).
- Python helper syntax and simulated bidirectional stream relay (64 KiB each direction): PASS.

The macOS Objective-C helper and real Windows RFCOMM connection cannot be compiled/run against the respective platforms in Linux. Real radio interoperability, GUI appearance and packaging on the target operating systems are not yet verified.
