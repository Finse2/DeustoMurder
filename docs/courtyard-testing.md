# Courtyard lobby verification

Run these commands from the repository root with JDK 25 and Python 3. The launcher compiles Java sources into `build/courtyard/classes` and adds the bundled resources and JDBC driver to the classpath.

| Command | Result |
| --- | --- |
| `python tools/lobby.py demo` | Opens a resizable offline rehearsal. Four names arrive sequentially. Each arrival draws an available character from the six-model cast. Choose a player to leave or rejoin, or use the group controls. |
| `python tools/lobby.py test` | Runs the scene lifecycle, socket, identity, match, dice, board, deck and profile statistics checks. |
| `python tools/lobby.py snapshot build/courtyard.png` | Saves all four occupied slots in a 1280 × 900 offscreen rendering of the production scene. |
| `python tools/lobby.py window-test --capture build/courtyard-host.png` | Opens the real host and guest windows, clicks the host start action during an arrival and checks late-join behavior. The optional capture includes the host controls. A desktop session is required. |
| `python tools/lobby.py benchmark` | Measures four walkers and four idle actors with floor effects enabled and disabled. |
| `python tools/lobby.py demo --low-quality` | Opens the rehearsal with 192-pixel decoded sprites, a 33 ms redraw timer and floor effects disabled. |

## Desktop acceptance procedure

| Action | Check |
| --- | --- |
| Open the rehearsal and watch the four arrivals. | Architecture and lanterns stay fixed. Each player walks on marble toward a separate position, turns, settles and gains a profile label. Earlier players keep their positions and character models. |
| Click **Leave all**, then **Join all**. Leave one person mid-entrance and immediately rejoin them. | The overlay fades, the departing actor walks off, and the returning player finishes with one actor and one label in the assigned slot. |
| Pause while actors walk, resize to portrait and landscape, then resume. Toggle floor effects. | Feet remain on the same point of the photograph. Pausing freezes motion. Only the floor treatment changes when toggled. |
| Run two game clients with independent local player profiles. Host in the first and join using its server code in the second. Repeat with a manual address and port. | Both clients show the same names, slots and host badge. The newly connected client sees earlier occupants already in place. |
| Fill the lobby using four distinct profiles, then try to join with a fifth. | The server declines the fifth connection. All four connected clients keep their current avatars and positions. |
| Change one player's profile picture through the game, then join with a fresh profile that has no picture. | Both clients display the updated picture and the fresh profile receives the default picture. Names stay associated with the correct actors. |
| Start a match from the host while a guest is entering. Close the lobby or disconnect the host in a fresh session. | Both clients receive the match start. Session teardown frees the server port, clears the roster and returns guests to the menu. |
| Open settings, profile statistics and achievements through their usual controls. | Stored values are available and normal navigation still works. |

The offline rehearsal creates in-memory entries and requires no server or profile database. The socket tests open ephemeral loopback ports. The benchmark paints a reusable RGB surface on the Swing event thread with a fixed 1/60-second simulation step. Its numbers measure rendering cost. Monitor presentation, vsync, network latency and operating-system scheduling are outside that measurement.

## Measured performance

Measured November 29, 2026, on Windows 11 with an AMD Ryzen 9 9950X3D2, 32 logical processors and Temurin JDK 25.0.4.1. The software Java2D benchmark painted a 1280 × 900 surface after 60 warm-up frames. Its reproducible four-player cast includes the Detective, Heiress, Aristocrat and Butler. Each idle sample covers 240 frames with profile labels visible. Each arrival sample covers the first 90 frames of simultaneous walking, when characters are farther away and their labels are hidden.

| Sprite height cap | Phase | Floor effects | Mean wall time | P95 wall time | Swing thread CPU per frame |
| --- | --- | --- | ---: | ---: | ---: |
| 320 px | Idle | On | 2.16 ms | 2.83 ms | 2.08 ms |
| 320 px | Arrival | On | 0.74 ms | 0.94 ms | 0.87 ms |
| 320 px | Idle | Off | 1.60 ms | 2.08 ms | 1.37 ms |
| 320 px | Arrival | Off | 0.59 ms | 0.81 ms | 0.69 ms |
| 192 px | Idle | Off | 1.50 ms | 2.06 ms | 1.50 ms |
| 192 px | Arrival | Off | 0.51 ms | 0.63 ms | 0.52 ms |

All 660 sampled frames in each quality run finished within the 16.67 ms frame budget. The application advances animation time from the clock and samples the source clips at 24 FPS.

| Memory and startup | Standard | Low quality |
| --- | ---: | ---: |
| JVM heap after GC with the four-model cast and offscreen surface | 199.1 MiB | 95.0 MiB |
| Heap increase from before scene creation | 189.8 MiB | 85.7 MiB |
| JVM heap after every model has visited during the same four-player session | 279.3 MiB | 124.0 MiB |
| Startup to four requested costumes, backdrop and avatar decoded | 2.55 s | 2.10 s |

The four visible players are the seat limit. As people leave and new people draw different roles, the scene can cache all six character packs. Closing the lobby releases its image references and stops its decoder executor. The six models comprise 1,224 runtime PNGs and six metadata files, together about 50.6 MiB on disk. Editable Blender sources live outside the runtime resources. The lower-quality figures can be reproduced with `python tools/lobby.py benchmark --low-quality`.

## Executed checks

The scene checks exercise sequential and simultaneous changes, duplicate snapshots, a disconnect mid-entrance, rapid reconnects, late hydration, portrait updates, resize, pause/resume, completion callbacks, time-step independence, and front-to-back relationships. Tiny generated PNG fixtures cover missing assets, unreadable metadata, blank and corrupt frames, loop timing and one-shot completion. The desktop check opened both production windows and verified that a host could invoke the match-start callback during a guest entrance.

The four-client loopback test verifies that the fifth connection is refused, every client sees the same random casting, replacement guests can use either of the two higher-indexed character models, and a host shutdown ends the session. Ten repeated loopback runs passed. Mixed-version handshake checks also passed against the unmodified base revision `0bd953e` in each direction. The original five test entry points and the existing multiplayer identity and network match integration mocks passed.
