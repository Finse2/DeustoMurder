# Multiplayer protocol 2

Update the host, all guests and spectators together. Earlier builds use a different handshake and cannot join this version. Bluetooth still uses the TCP bridge. The local host now connects to 127.0.0.1 even when guests use a LAN address.

## Session rules

- The lobby creator passes a random host ticket to its loopback client. The server binds host privileges to that connection. A guest profile UUID identifies a participant in results. It does not authenticate a remote account or permit changes to a saved profile. Only play with trusted hosts. The transport does not provide encryption or remote account verification.
- Swing clients confirm readiness after board setup and dealing. The server waits for all human players or 30 seconds, then starts the full turn. Bots do not participate in this wait. Gameplay requests carry a match ID and a turn number. Pausing or resetting a timer does not change the turn number.
- If the host is kicked for inactivity, remaining guests can finish the game. The results screen then returns them to the main menu. Voluntary host departure still closes the server.
- Player and spectator packets use independent frames of at most 128 KiB, with direction-specific deserialization filters. Each connection has an ordered queue of 64 pending packets. A full queue or a blocked write closes the affected connection.
- The server allows 5 seconds for protocol negotiation and 10 seconds for the initial request. Established reads have a 30-second deadline. Writes have a 15-second deadline. Clients check for overdue heartbeat replies every two seconds with a 15-second limit.
- Results are journaled before the winner screen appears. The recovery worker applies pending receipts in order so database latency does not hold up the socket reader.

## Headless checks on Windows

Run from the repository root in PowerShell with a full JDK 21 or 25. The commands compile into a temporary directory, isolate the test profile and use loopback only. The receipt test uses an in-memory award writer with real temporary journal files. The separate database integration tests require a disposable rqlite instance.

```powershell
$work = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path "$work/classes","$work/home" | Out-Null
$files = Get-ChildItem innerProy/src,tests -Filter *.java -Recurse -File |
    ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' }
[IO.File]::WriteAllLines("$work/sources.txt", [string[]]$files, [Text.UTF8Encoding]::new($false))
javac -proc:none -encoding UTF-8 -cp 'lib/*' -d "$work/classes" "@$work/sources.txt"
if ($LASTEXITCODE) { throw 'Compilation failed' }
$classes = @(
    'Networking.transport.TransportTest',
    'Networking.server.MatchLifecycleTest',
    'achievements.ReceiptRecoveryTest',
    'mockClasses.NetworkMatchIntegrationMock',
    'mockClasses.testing.LobbyNetworkTest',
    'mockClasses.MultiplayerIdentityMock',
    'mockClasses.AdminServerMock',
    'mockClasses.afkSystems.AfkIntegrationTest',
    'mockClasses.afkSystems.AfkGuestIntegrationTest'
)
foreach ($test in $classes) {
    java -ea "-Duser.home=$work/home" "-Djava.awt.headless=true" -cp "$work/classes;lib/*;innerProy/ressources" $test
    if ($LASTEXITCODE) { throw "$test failed" }
}
java -ea "-Duser.home=$work/home" "-Djava.awt.headless=true" -cp "$work/classes;lib/*;innerProy/ressources" Networking.server.MatchLifecycleTest --timeout
if ($LASTEXITCODE) { throw 'Preparation timeout check failed' }
```

For manual acceptance, run app.Main on two updated installations, start with different animation settings, make a suggestion and choose a refutation, then return to the lobby and start a rematch. Also test a real Bluetooth link, the native packages, and clean and upgraded database installations before release.
