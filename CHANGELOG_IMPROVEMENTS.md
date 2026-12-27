# DeustoMurder — Registro de mejoras

## 2026-12-27 · Lote 1

**Base:** `04d17ac`. No había cambios locales en el código fuente; solo en archivos de `graphify-out/` regenerados por `graphify update`.

### ERR-01 · Excepción ignorada en `InventoryDialog.initialize()`
- **Archivo:** `innerProy/src/ui/cosmetics/InventoryDialog.java` (L56-58)
- **Antes:** `catch(Exception ignored){}`. Si fallaba la consulta del logro `WIN_GAMES` en el `SwingWorker`, el inventario no se verificaba y no quedaba ningún rastro.
- **Después:** se restaura el flag de interrupción ante `InterruptedException` y se registra `[COSMETICS] Loadout verification failed: …` en `System.err` para el resto de excepciones.
- **Comportamiento:** el flujo y la interfaz no cambian. Solo se añade el registro del fallo.

### Verificación
- **Compilación:** `javac --encoding UTF-8 -cp lib/*` sobre los 401 archivos de `innerProy/src`. Exit 0, antes y después.
- **Pruebas:** 12 de 12 OK antes y después, ejecutadas sin interfaz gráfica (`-Djava.awt.headless=true`).

| Prueba | Antes | Después |
|---|---|---|
| achievements.ReceiptRecoveryTest | OK | OK |
| activation.Screen.MatchHandoffTest | OK | OK |
| game.offline.NotebookTest | OK | OK |
| Networking.server.MatchLifecycleTest | OK | OK |
| Networking.transport.TransportTest | OK | OK |
| utils.JDBC.ManagedPortTest | OK | OK |
| mockClasses.testing.DeckManagerTest (8/8) | OK | OK |
| mockClasses.testing.GameStartTest (13/13) | OK | OK |
| mockClasses.testing.LobbyNetworkTest | OK | OK |
| mockClasses.testing.PlayableMatchMockTest | OK | OK |
| mockClasses.testing.ProfileStatisticsIntegrationTest | OK | OK |
| mockClasses.testing.BluetoothTransportTest | OK | OK |

- **No ejecutadas:** se necesita pantalla o son benchmarks. Son `CourtyardTest`, `CourtyardWindowTest`, `CourtyardAssetsTest`, `CourtyardBenchmark`, `AnimationFrameRateMock` y `DiceRollAnimationTest`.
- **Graphify:** no se actualizó tras el lote 1 porque no hubo cambio estructural. Sí se actualizó antes de la auditoría (`graphify update .`) porque el `git pull` había dejado el grafo desactualizado.

## 2026-12-27 · Lotes 2 a 5 y borrados aprobados

### Lote 2 · TEST-01 — Scripts de pruebas (hecho)
- **Nuevos:** `scripts/test.ps1` y `scripts/test.sh`. Compilan `innerProy/src` y `tests/` en `build/tests/` (ignorado por git), ejecutan las 12 pruebas sin interfaz gráfica y guardan un log por prueba en `build/tests/logs/`. Devuelven exit 1 si alguna falla.
- **Verificación:** `test.ps1` 12/12, exit 0; `test.sh` 12/12, exit 0. Prueba negativa: con una clase inexistente, `test.sh` devuelve exit 1.

### Lote 3 · ERR-03 (descartado tras el análisis)
`Game.rollDice` (L321-343) lanza `IllegalStateException` en varios casos. Con el orden propuesto, registrar la tirada antes de tirar, una excepción dejaría `TurnRules` marcado como tirado sin dados. El orden actual es el correcto. No hay cambio de código.

### Lote 4 · ERR-02 (descartado tras el análisis)
Notificar `onDisconnected()` fuera del monitor de `GameClient` permitiría que un `connect()` se colara antes. El `onDisconnected()` tardío ejecutaría `Client.closeBluetooth()` (`getAndSet(null)`) y cerraría el puente de la sesión nueva. Hoy no hay interbloqueo demostrado. No hay cambio de código.

### Lote 5 · CC-03 (descartado en su forma actual)
Sin un logger, `printStackTrace()` es el único sitio donde se conserva la traza. Sustituirlo reduciría el diagnóstico. Queda propuesto un logger común (`java.util.logging`), pendiente de aprobación.

### Borrados aprobados
- **CC-02:** `git rm assets/innerProy/src/Networking/bluetooth/BluetoothBridge.java`. Antes se comprobó con `cmp` que era idéntico al original y que ningún script lo referencia.
- **CC-04:** `git rm --cached .DS_Store`. El archivo local se conserva y ya está en `.gitignore`.

### Verificación final
- `scripts/test.sh`: compilación correcta y 12/12, exit 0.
- **Graphify:** actualizado con `py -m graphify update .` tras eliminar el archivo.
- Los cambios quedan preparados en el índice (staged) por `git rm`. No hay commits ni pushes.

## 2026-12-27 · Lote 5b · CC-03 — Logger común (aprobado)

- **Nuevo:** `innerProy/src/utils/AppLog.java`. Método `error(Class, String, Throwable)` sobre `java.util.logging`, nivel `SEVERE`, con la traza completa.
  - En el juego, los registros los imprime el `StartupHandler` que `app/StartupConsole` ya instala en el logger raíz: `[SEVERE] clase: mensaje` más la traza, coordinado con la consola de arranque animada.
  - Fuera del juego (pruebas y otros `main`), `AppLog` fija el mismo formato de una línea en `SimpleFormatter`, salvo que haya una configuración JUL explícita.
- **Sustituidos:** 21 `printStackTrace()` en 12 archivos.
  - `MainScreen` (7), `InGameScreen` (3), `ArchitectDialog` (2), `ProfileStatisticsDialog`, `LobbyScreen`, `AdminCommandManager`, `AchievementsDialog`, `ProfileAchievementPanel`, `OfflineMatchScreen`, `GameSettings`, y los `onError` por defecto de `Client` y `GameClient`.
  - En `MainScreen` (logros) y `GameSettings`, el `System.err.println` previo se fusionó con el mensaje del log.
  - El único `printStackTrace` restante es el de `StartupConsole`, que es el propio handler.
- **Sin cambios de comportamiento:** los toasts, los diálogos y los flujos de recuperación son los mismos. Solo cambia cómo se registra el error.
- **Incidencia corregida durante el lote:** el script de sustitución convirtió CRLF en LF en los 12 archivos. Se restauró el CRLF comparando con `HEAD`. El diff final es de 1 a 8 líneas por archivo. `AppLog.java` y `test.ps1` se dejaron en CRLF, como el resto de `.java` y `.ps1`.
- **Verificación:**
  - `scripts/test.sh` y `scripts/test.ps1`: 12/12, exit 0.
  - Formato comprobado con un programa de prueba en el scratchpad (fuera del repositorio), con y sin `StartupConsole.configureLogging()`: `[SEVERE] LogDemo: Demo failure.` seguido de la traza.
  - Graphify actualizado (clase nueva).

## 2026-12-27 · Lote 6 · PERF-01 — Medido y no aplicado

- **Medición:** benchmark en el scratchpad, fuera del repositorio. Usa las clases compiladas sin modificar y JDK 25, sin interfaz gráfica, con 3 ejecuciones de 40 iteraciones (5 de calentamiento).
  - Construir `ui.match.cardDisplayer.CardRenderer` con las 21 cartas decoradas como en `PlayableMatchController.decorateCards`: mediana de 0,023-0,027 ms por carta y p90 de 0,030-0,047 ms. Reconstruir una mano de 6 cartas cuesta 0,14-0,16 ms de mediana y 0,4-0,7 ms como máximo.
  - Carga inicial de los enums de `utils.AllPaths.DefaultCardModels`: `ActorsData` 293-428 ms (incluye el arranque de `ImageIO`), `WeaponsData` 166-210 ms y `RoomsData` 940-976 ms.
- **Resultado:**
  - La caché propuesta **no se aplica**. Las imágenes ya se cargan una sola vez en los enums, y reconstruir la mano cuesta menos del 1 % de un frame.
  - Las clases donde se detectó el problema (`ui/match/CardRenderer.java` y `ui/match/PlayersCardsRenderer.java`) son código muerto. Nuevo hallazgo CC-06; su borrado requiere aprobación.
  - Nuevo candidato PERF-04: la carga inicial de unos 1,3 s podría congelar la interfaz si ocurre en el EDT. Falta confirmarlo en ejecución.
- **Código:** sin cambios. Las pruebas, sin cambios desde el lote 5b (12/12).

## 2026-12-27 · Lote 7 · CC-06 (borrado) y PERF-04 (registro temporal)

### CC-06 · Clases muertas eliminadas (aprobado)
- `git rm innerProy/src/ui/match/CardRenderer.java innerProy/src/ui/match/PlayersCardsRenderer.java` (1161 líneas).
- Antes de borrar se comprobó que nada en `innerProy/` ni en `tests/` las referencia, ni por nombre cualificado ni desde su paquete.
- **Verificación:** `scripts/test.sh` compila y da 12/12 (exit 0). Graphify actualizado.

### PERF-04 · Registro temporal de la carga de imágenes de cartas
- **Archivo:** `innerProy/src/utils/AllPaths.java`. Solo se añaden 35 líneas, todas marcadas con `TEMPORARY (PERF-04)`, y se conserva el CRLF:
  - una clase anidada `LoadTrace`;
  - en los constructores de `ActorsData`, `WeaponsData` y `RoomsData`, una llamada `LoadTrace.begin(...)`;
  - tras sus constantes, un bloque `static { LoadTrace.end(...); }`.
- **Salida** (una línea por tabla y una sola vez por ejecución):
  `[PERF-04] RoomsData loaded in 818.8 ms on thread 'AWT-EventQueue-0' (EDT=true), triggered by Clase.metodo:linea`
- **Verificación del registro:** en un programa de prueba en el scratchpad, la carga desde `main` muestra `EDT=false` y la carga desde `invokeAndWait` muestra `EDT=true`, cada una con su disparador correcto. Las cargas siguientes no vuelven a imprimir. 12/12 en `scripts/test.sh`.
- **Pendiente:** ejecutar el juego real y empezar una partida para obtener las tres líneas. Después hay que **quitar este registro**.

## 2026-12-27 · Lote 8 · Retirada del registro temporal PERF-04

- `innerProy/src/utils/AllPaths.java` vuelve a ser idéntico a `04d17ac`: se eliminan las 35 líneas `TEMPORARY (PERF-04)` y no queda ninguna referencia a `LoadTrace`.
- **PERF-04 sigue sin confirmar:** no se llegó a ejecutar una partida real con el registro activo.
- **Verificación:** `scripts/test.sh` da 12/12 (exit 0). Graphify actualizado.

## 2026-12-27 · Lote 9 · ARQ-04 — `PlayableMatchController` movido a `ui.match` (aprobado)

- `git mv innerProy/src/Networking/match/PlayableMatchController.java innerProy/src/ui/match/PlayableMatchController.java`. Se conserva el historial: git lo detecta como renombrado.
- **Cambios (7 líneas):**
  - `package Networking.match;` pasa a ser `package ui.match;`;
  - se eliminan 3 imports que pasaron a ser del mismo paquete (`ui.match.AccusationCard`, `BoardLayout`, `RefutationDialog`);
  - `MainScreen` importa `ui.match.PlayableMatchController`.
- **Análisis previo:**
  - la clase no usaba ninguna clase hermana de `Networking.match` ni miembros con acceso de paquete;
  - su único consumidor es `MainScreen`, que ya estaba en otro paquete;
  - no hay referencias por texto ni reflexión en el código fuente (`out/` es la salida de compilación de IntelliJ, ignorada);
  - el comodín `import Networking.match.*` de `AchievementRecoveryMock` no usa esta clase.
- **Efecto medido:** `Networking` ya no importa nada de `ui`, así que el ciclo `Networking ↔ ui` (ARQ-02) queda roto.
- **Incidencia corregida:** `sed -i` de Git Bash reescribió los dos archivos con LF. Se restauró el CRLF en modo binario y se comprobó con `git ls-files --eol` que ningún archivo con CRLF en el índice queda en LF en la copia de trabajo.
- **Verificación:** `scripts/test.sh` compila todo, mocks incluidos, y da 12/12 (exit 0). Graphify actualizado.

## 2026-12-27 · Lote 10 · ARQ-01 y ARQ-05 — El dominio deja de depender del tablero Swing (aprobado)

- **Primero, la red de seguridad:** nueva prueba `tests/game/turns/MovementEquivalenceTest`, que se pasó **antes** de tocar nada. Compara `DicePathfinder` (resaltado del cliente) con `ServerMovementValidator` (servidor) en 1320 escenarios: 220 casillas de salida, con y sin fichas bloqueando, y límites de 1, 3 y 12 pasos. Exige las mismas casillas y las mismas distancias. Reutiliza un único `BoardLayout` porque crear uno tarda en torno a 1 s (medido): una primera versión que creaba uno por escenario no terminó en 10 minutos.
- **Nueva interfaz `model/board/BoardGrid`:** de solo lectura, con `getTileAt`, `COLUMNS`, `ROWS` y `contains`. `BoardLayout` la implementa, y sus constantes `GRID_COLUMNS` y `GRID_ROWS` toman el valor de ella.
- **`DicePathfinder`:** recibe un `BoardGrid` y ya no importa `ui`. Los llamadores (`PlayableMatchController`, `PlayableMatchMock` y la prueba) no cambian, porque `BoardLayout` es un `BoardGrid`.
- **`Game`:**
  - se eliminan `board`, `setBoard`, `getBoard`, `moveValidator` y `getMoveValidator`, que no tenían llamadores en producción;
  - `isValidMove`, `movePiece` y `getPlayerRoomName` usan siempre `ServerMovementValidator`, la rama que ya se ejecutaba en producción;
  - los repintados por eliminación y por fin de partida pasan por el nuevo `setBoardChangeListener(Runnable)`.
- **`GameInitializer`:** deja de construir `MoveValidator`.
- **Mocks** (`InGameScreenMock`, `PlayableMatchMock`, `PlayableMatchMockTest`): `game.setBoard(board)` pasa a ser `game.setBoardChangeListener(board::repaint)`.
- **Borrado (aprobado):** `game/turns/MoveValidator.java`, que ya no tenía ningún uso.
- **Efecto comprobado:** ni `game` ni `model` importan nada de `ui`, así que el ciclo `game ↔ ui` (ARQ-02) queda roto.
- **Lo que no cambia:** las reglas de movimiento, la red y la interfaz. Los mocks dejan de mover la ficha a través del tablero dentro de `Game.movePiece`, pero ningún mock ni ninguna prueba llamaba a ese método.
- **Verificación:** `scripts/test.sh` y `scripts/test.ps1` dan 13/13 (exit 0) con la prueba nueva añadida a la lista. Los finales de línea están comprobados con `git ls-files --eol`. Graphify actualizado.

## 2026-12-27 · Lote 11 · ARQ-03 — Primera extracción de `GameServer` (aprobado)

- **Primero, la red de seguridad:** nueva prueba `tests/Networking/server/AdminCommandTest`, que se pasó **antes** del cambio. Monta tres partidas reales por loopback (2 jugadores) y prueba:
  - los errores de uso;
  - `INSPECT_HAND`, por ID y por nombre;
  - `REVEAL_SOLUTION`, que da 3 líneas, una por tipo de carta;
  - `PAUSE` y `RESUME`, incluido repetirlos;
  - `SET_TURN_TIME`, en pausa y en marcha, comprobado con el paquete del temporizador;
  - `TELEPORT` y su difusión a los clientes;
  - `SET_DICE`: la tirada siguiente suma 7;
  - los finales `COLLAPSE`, `FORCE_WIN` y `KICK`. `KICK` rechaza al anfitrión.
- **Hallazgo al escribir la prueba (no es un fallo):** teletransportar al jugador que tiene el turno consume su tirada y su movimiento (`TurnRules.registerAdministrativeTeleport`). Es el comportamiento previsto, así que la prueba teletransporta al jugador que espera.
- **Nueva clase `Networking/server/AdminCommands`:** sin estado y de acceso de paquete. Recibe de `GameServer` `requireArguments`, `requireConfirmation`, `number`, `player`, `cards` y la búsqueda `freeRoomPosition` de `TELEPORT`. Los mensajes de error son idénticos.
- **`GameServer`:** pasa de 2231 a 2144 líneas. El `switch` de `executeAdminCommand` se queda, porque modifica estado del servidor bajo su monitor.
- **Descartados, con su motivo, en `TECHNICAL_AUDIT.md` (ARQ-03):** `SpectatorService` y `LobbyReturnCoordinator`.
- **Verificación:** `scripts/test.sh` y `scripts/test.ps1` dan 14/14 (exit 0). Los finales de línea están comprobados. Graphify actualizado.

## 2026-12-27 · Lote 12 · CC-01 — Partir métodos largos de pintado (aprobado)

- **Método de verificación:** antes del cambio se grabó el SHA-256 de los píxeles de cada componente en estados fijos. Los campos de animación se fijaron por reflexión y el temporizador se detuvo. Después del cambio se exigió que todos coincidieran. Las herramientas son desechables (scratchpad) y no se añaden al repositorio.
  - `NoirActionButton`: 3456 estados, en modo headless. Cubren los 3 estilos, 4 tamaños (entre ellos el mínimo de 3×3), con y sin subtítulo, activado y desactivado, hover, pulsación, foco, brillo, onda y carga. Grabar dos veces sobre el mismo código dio al principio 6 diferencias: los puntos de carga dependen del reloj y la escala de pulsación los desplaza. Se enmascaró la franja derecha solo en los estados de carga, porque `paintLoadingDots` no se toca, y la comparación quedó estable en 5 ejecuciones seguidas.
  - `CardInspectionOverlay`: 96 estados (apertura, ángulo de giro e inclinación del ratón) con una ventana real, porque la superposición solo pinta si la carta de origen está visible. Se compara también el rectángulo de la zona clicable (`hitShape`). Es estable en ejecuciones repetidas.
- **`NoirActionButton.paintComponent`:** pasa de 160 a 30 líneas. Se extraen `applyPressScale`, `palette` (con un `record Palette`), `paintBody`, `paintLabels` y `paintArrow`, en el mismo orden de pintado. Resultado: **idéntico en 3456 de 3456 estados.**
- **`CardInspectionOverlay.paintComponent`:** pasa de 359 a 35 líneas, la mayoría eran líneas en blanco dobles. Se extraen `paintBackdrop`, `cardTransform`, `paintCard` y `paintCaptions`. Resultado: **idéntico en 96 de 96 estados**, zona clicable incluida.
- **`CardInspectionOverlay.tick`:** pasa de 150 a 49 líneas. Se quita el relleno de líneas en blanco y se extrae `advanceFlip`. Depende del reloj, así que se verificó revisando el diff sin espacios: solo se mueve el bloque del giro, sin cambiar ninguna expresión.
- **Se dejan como están, con su motivo:** `BoardFactory.createRawRooms` (tabla de datos) y `MainScreen.ClientConnection` (es una clase interna, corresponde a ARQ-03).
- **Pendientes:** los métodos de diálogos y de conexión de red, que necesitan antes una prueba.
- **Verificación:** `scripts/test.sh` y `scripts/test.ps1` dan 14/14 (exit 0). Los finales de línea son CRLF, comprobados con `git ls-files --eol`. Graphify actualizado.

## 2026-12-27 · Lote 13 · Cierre de la auditoría: ARQ-02, ARQ-03, CC-01 y PERF (aprobado)

### ARQ-02 · Dos ciclos de paquetes menos (de 15 a 13)
- **Nuevo `innerProy/src/model/board/RoomNames.java`:** reúne los nombres de las salas.
  - `utils.AllPaths.BoardRooms.NAME_*` los reexpone como constantes de compilación, así que ningún llamador cambia.
  - `BoardFactory` deja de importar `utils`. Rompe `model ↔ utils`.
- **`AllPaths`:** se borra el `import achievements.AchievementType`, que no se usaba.
- **`LobbyRoster`:** `git mv` de `activation/Screen/Lobby` a `ui/lobby`, con los imports actualizados en 15 archivos (4 de `activation`, 5 mocks, 2 de `ui` y 4 pruebas). Rompe `ui ↔ activation`.
  - Antes se comprobó que solo tiene miembros públicos o privados, que no usa clases de su paquete y que nadie lo importa con comodín.
- **No se mueve `utils/JDBC`:** solo renombraría el ciclo. Los motivos y los 13 ciclos restantes están en `TECHNICAL_AUDIT.md`.

### ARQ-03 · `TurnClock` sale de `GameServer`
- **Nuevo `innerProy/src/Networking/server/TurnClock.java`:** tarea programada, plazo, secuencia, último segundo emitido, duración y pausa de administración.
- **`GameServer`:** pierde siete campos y 27 líneas netas (34 añadidas, 61 quitadas).
  - Todos los usos pasan por el reloj: bots, instantánea de espectador, plazo y pausa en `handleGameAction`, refutación, `PAUSE`, `RESUME`, `SET_TURN_TIME` y `closeActiveGame`.
  - La sincronización no cambia: `TurnClock` solo se usa bajo el monitor de `GameServer`.
- **`tests/Networking/server/AdminCommandTest.java`:** cuenta los `TURN_CHANGED` y comprueba que, con `SET_TURN_TIME 5`, el turno avanza solo antes de 9 s.
  - Con el `GameServer` de `HEAD` compilado aparte: 7 PASS.
  - Con el nuevo: 7 PASS.
  - Antes de añadir esa comprobación, la prueba se repitió 3 veces y dio 6 PASS cada vez.
- `MatchLifecycleTest --timeout`: los 4 PASS, incluido el plazo de preparación.

### CC-01 · Seis métodos más
Los bloques se mueven tal cual, en el mismo orden, a métodos privados.

| Método | Antes | Después | Métodos nuevos |
|---|---|---|---|
| `GameHistoryPanel` (constructor) | 230 | 19 | `createTitleRow`, `configureFilters`, `createHeading`, `createEntriesPane`, `configureTurnBox` |
| `ChatRenderer` (constructor) | 163 | 25 | `configureMessageList`, `createMessageScroll`, `createInputBar`, `configureChannels` |
| `ChatRenderer.BubbleRenderer.getListCellRendererComponent` | 230 | 30 | `bindMessage`, `sizeBubble` (devuelve el record `BubbleSize`), `alignBubble` |
| `InGameScreen.defineScreenPanels` | 166 | 25 | `defineLeftColumn`, `defineBoardLayer`, `defineRightColumn`, `defineFooter` |
| `GameActionsPanel.createSuggestionDialog` | 266 | 100 | `createSuggestionFields`, `createSuggestionFooter` (118; contiene la lógica de envío sin cambios) |
| `BakerStreetDialog` (constructor) | 234 | 44 | `createHeader`, `createPlaque`, `createLetter`, `createFooter` |

- **Verificación con una herramienta desechable, que no se añade al repositorio:**
  - Compila la versión anterior y la nueva en *class loaders* separados y monta cada escenario en una ventana real.
  - Compara el SHA-256 de los píxeles y un volcado del árbol de componentes: clase, límites, visibilidad, fuente, colores, borde, opacidad, tamaño preferido, textos, *tooltips*, número de listeners, elementos de los combos y *layout*.

  | Clase | Casos | Componentes | Resultado |
  |---|---|---|---|
  | `GameHistoryPanel` | 2 | 76 | Idénticos |
  | `ChatRenderer` | 3 | 233 | Idénticos |
  | `InGameScreen` | 1 | 658 | Idénticos (solo árbol, por sus animaciones) |
  | Diálogo de sugerencia | 2 | 72 | Idénticos |
  | `BakerStreetDialog` | 1 | 36 | Idénticos; también el tamaño (540×712), el botón por defecto, la modalidad y el cierre |

  - Partes que dependen del reloj:
    - El historial usa fechas fijas.
    - En el chat se enmascara la franja de pestañas, que se anima en reposo.
    - Dos discrepancias del chat se debieron a que la hora de los mensajes cambió de minuto entre una construcción y otra. Al repetir la comparación, salió idéntica.
  - **Control negativo:** cambiar una letra de un texto del historial da 4 diferencias, y al revertir vuelve a salir idéntico.
  - **Comportamiento de la sugerencia** en las dos versiones, con el diálogo visible:
    - El botón de envío solo se habilita con sospechoso y arma.
    - Al pulsarlo se invoca el *callback* con la selección.
    - El diálogo se cierra.
- **Sin tocar, a propósito:** `MainScreen.openConnection` y `RootTerminalDialog.authenticate`. Son lógica de red y de credenciales sin ninguna prueba, y una red de seguridad útil necesita un servidor y un servicio de administración simulados.

### PERF-02 y PERF-03 · Medidas
- **PERF-02**, con un microbenchmark desechable: en las 180 casillas de pasillo y 12 pasos, una búsqueda cuesta 0,22, 0,065 y 0,037 ms en tres rondas, y `collectRoomDestinations` entre 0,009 y 0,013 ms. **Descartado.**
- **PERF-03**, con `CourtyardBenchmark` (1280×900, dos ejecuciones):

  | Fase | Media | p95 | Fotogramas de más de 16,7 ms |
  |---|---|---|---|
  | Reposo, con efectos | 4,31-4,71 ms | 8,34-8,70 ms | 0 y 1 de 240 |
  | Llegada, con efectos | 1,61-1,96 ms | — | 0 de 90 |

  Queda a **baja prioridad**.
- **PERF-04:** sigue sin confirmar, porque necesita una partida real.

### Segunda pasada, solo estática
- **Timers:** 60 `new Timer(` en 43 archivos, más 11 clases que usan `AnimationFrameRate.timer`. Toda clase que crea un Timer tiene un camino de `stop()`.
- **Audio:** los `Clip` se cierran, también si la pantalla se descarta durante la carga, y `AudioManager` libera su semáforo en `finally`.
- No se encontraron fugas.

### Verificación del lote
- `scripts/test.sh` y `scripts/test.ps1`: 14/14 (exit 0).
- Ningún archivo CRLF ha pasado a LF (`git ls-files --eol`), y los dos archivos nuevos son CRLF. Graphify actualizado (`py -m graphify update .`).

## 2026-12-27 · Lote 14 · Revisión de logros ante fallos parciales (solo análisis, sin cambios de código)

- **Revisado:**
  - `AchievementService`, `AchievementRecoveryService`, `PendingAchievementStore` y `AchievementManager`.
  - `StatisticsDAO.recordNetworkMatch`, `AchievementMatchDAO.applyCompletedMatch`/`processMatch` y `AchievementDAO.updateProgress`/`evaluateAndUnlock`.
  - Los *triggers* de MigrationV7 y MigrationV8, y los llamadores en `MainScreen` y `ApplicationContext`.
- **Conclusión:** el diseño es consistente. Detalle en la sección 3 de `TECHNICAL_AUDIT.md`.
  - Cada escritura es atómica: una sola sentencia, con el *trigger* `AFTER INSERT` en esa misma sentencia.
  - Cada escritura es idempotente.
  - El recibo se guarda en disco antes de tocar la base de datos.
  - La recuperación respeta el orden y se detiene en el primer fallo.
- **Nuevos hallazgos P3:**
  - **ACH-01:** el aviso de desbloqueo se pierde tras un fallo parcial. Solo afecta al log; los datos quedan bien. Sin acción.
  - **ACH-02:** si el contador de recibos se corrompe, bloquea todos los recibos siguientes y no se repara solo. Propuesta pendiente de aprobación.
- **No ejecutado:** `mockClasses/AchievementRecoveryMock`. Cubre con base de datos real los fallos antes de escribir, después de confirmar y entre estadísticas y logros, además del reintento programado y un recibo dañado. Pero usa `DatabaseService.getInstance()`, es decir, la base de datos local configurada, y crea jugadores de prueba. No está en `scripts/test.*`.

## 2026-12-27 · Lote 15 · ACH-02 · Contador de recibos reconstruible (aprobado)

- **`innerProy/src/achievements/PendingAchievementStore.java`:**
  - `enqueue` calcula el siguiente orden como el máximo entre `readCounter`, que devuelve 0 si el contador falta o está dañado y lo avisa en el log, y `highestOrder`, el mayor `order` de los recibos legibles del perfil.
  - Los recibos ilegibles se saltan al calcular ese máximo. `list` los sigue rechazando, así que la recuperación sigue detenida en ellos.
  - Si el contador llega a `Long.MAX_VALUE`, se sigue lanzando una excepción.
- **Además:** antes, si el contador faltaba pero quedaban recibos, el nuevo recibía el orden 1 y se adelantaba a los pendientes. Ahora no.
- **Prueba:** `tests/achievements/ReceiptRecoveryTest` comprueba que, con el contador dañado y después borrado, se pueden guardar dos recibos más y el orden se mantiene. **Antes del arreglo fallaba** con `Invalid pending result size: ...receipt.order`.
- **Verificación:** `scripts/test.sh` y `scripts/test.ps1` dan 14/14 (exit 0).

## 2026-12-27 · Lote 16 · Análisis cuantitativo de código duplicado (solo análisis, sin cambios de código)

- **Herramienta:** un detector desechable de copias exactas en Python, que no se añade al repositorio. Normaliza comentarios y espacios, ignora las líneas triviales y compara ventanas de 8 líneas significativas.
- **Resultados:**
  - `innerProy/src`: 1.770 de 63.476 líneas duplicadas (2,8 %).
  - Producción sin `mockClasses`: 1.113 de 53.727 (2,1 %).
  - `mockClasses`: 6,7 %.
  - `tests/`: 0 %.
  - Con ventanas de 15 líneas: 0,8 %.
- **Hallazgos nuevos:**
  - **DUP-01:** `AccusationCard` y `DetectiveCard` comparten 84 líneas.
  - **DUP-02:** `resizeIfNecessary` está copiado en `MainScreen` e `InGameScreen`.
  - **DUP-03:** ayudantes de estilo copiados entre diálogos; es opcional.
- **Aceptables:** la repetición en las migraciones es intencionada, y la del enum de permisos son datos. Detalle en la sección 4 de `TECHNICAL_AUDIT.md`.
- **Límite:** las copias renombradas solo se buscaron con una pasada normalizada, que dio falsos positivos estructurales y ningún hallazgo nuevo.

## 2026-12-28 · Lote 17 · DUP-01 y DUP-02 (aprobado)

- **DUP-02:**
  - Nuevo `innerProy/src/ui/ImageScaling.java`.
  - `resizeIfNecessary` se mueve tal cual; las dos copias eran idénticas, comprobado con `diff`.
  - `MainScreen` (foto de perfil, 512 px) e `InGameScreen` (retratos, 160 px) lo llaman y pierden su copia privada.
- **DUP-01:**
  - Nuevo `innerProy/src/ui/match/CaseFileLayout.java`, de paquete, con `createPaper`, `createPaperScroll`, `createPlayerPanel`, `createOptionGrid` y `addSection`.
  - Lo que cambia entre las dos tarjetas se pasa como parámetro: la insignia «CLASSIFIED» en oro o «PRIVATE» en gris, la etiqueta de estado «PENDING» o el contador, y el espacio entre secciones (12 o 14).
  - La lógica de selección se queda en cada tarjeta: los `NoirRadioButton` con su `ButtonGroup` en `AccusationCard`, y los `NoirCheckBox` con los contadores y las `CardRef` en `DetectiveCard`.
  - `AccusationCard` pasa de 946 a 754 líneas y `DetectiveCard` de 628 a 430.
- **Verificación:**
  - **Interfaz:** con la herramienta desechable del lote 13, y la versión anterior compilada aparte, la tarjeta de acusación y la del detective, a tamaño normal y estrecho, dan píxeles y árbol idénticos: 3 casos y 207 componentes.
  - **Comportamiento, idéntico en ambas versiones:**
    - En la acusación, el estado y los colores tras seleccionar y el botón de envío.
    - En el detective, las marcas, los contadores, `markedCards` y `restoreMarks`.
  - **Duplicación:** el detector ya no encuentra ninguno de los dos bloques. En producción baja de 1.113 a 917 líneas (de 2,1 % a 1,7 %).
  - `scripts/test.sh` y `scripts/test.ps1` dan 14/14 (exit 0).

## 2026-12-28 · Lote 18 · DUP-03 (aprobado)

- Nuevo `innerProy/src/ui/noir/NoirComponents.java`:
  - `sectionTitle(title, font)` y `divider()` sustituyen las copias privadas de `CaseSummaryDialog` y `ProfileDialog`; cada diálogo pasa su propia fuente (`TITLE_FONT` o `SECTION_FONT`).
  - `styleToggle(button, height)`, de paquete, aplica el estilo común de `NoirCheckBox` (34 px) y `NoirRadioButton` (36 px). El pintado propio de cada uno no cambia.
- `createButton` de `ProfileStatisticsDialog` y `activation/Screen/SettingsDialog` no se toca: ninguna de las dos clases se usa (la aplicación usa `ui.settings.SettingsDialog`). Se propone borrarlas, con aprobación.
- **Verificación:**
  - **Interfaz:** el diálogo de perfil, el resumen de caso y una rejilla de casillas y botones de radio (marcados, sin marcar y deshabilitados), contra la versión anterior compilada aparte.
    - Los píxeles son idénticos.
    - En el árbol solo cambia el nombre interno de la clase anónima del separador (`CaseSummaryDialog$anon` / `ProfileDialog$anon` → `NoirComponents$anon`).
    - La herramienta desechable admite ahora una espera por caso (`uicompare.wait`) para que acaben las animaciones del perfil, de hasta 950 ms. La base es estable en tres ejecuciones.
  - **Duplicación:** en producción baja de 917 a 857 líneas (de 1,7 % a 1,6 %).
  - `scripts/test.sh` y `scripts/test.ps1` dan 14/14 (exit 0).

## 2026-12-28 · Lote 19 · Borrado de dos diálogos sin uso (aprobado)

- Se borran `innerProy/src/activation/Screen/ProfileStatisticsDialog.java` y `innerProy/src/activation/Screen/SettingsDialog.java`.
  - Ninguna clase, prueba ni script los referenciaba. La aplicación abre `ui.settings.SettingsDialog` desde `MainScreen`, `LobbyScreen` e `InGameScreen`, y las estadísticas se muestran en `ui.profile.ProfileDialog`.
  - Solo los mencionaba el Javadoc generado de `docs/javadoc`, que no se modifica; desaparecerán cuando se vuelva a generar.
- **Verificación:** `scripts/test.sh` y `scripts/test.ps1` compilan todo `innerProy/src` y dan 14/14 (exit 0).

## 2026-12-28 · Lote 20 · Javadoc regenerado (aprobado)

- `docs/javadoc` se regenera con javadoc 25, con las mismas opciones que la versión del 9 de diciembre, deducidas de los HTML: `-private -use -splitindex -locale es`, título «DeustoMurder Technical Documentation» y ventana «DeustoMurder API».
- **Cambios en el contenido:**
  - Recoge los cambios de la auditoría: los paquetes nuevos `Networking/transport` y `ui/lobby`, y las clases nuevas, como `TurnClock`, `AdminCommands`, `RoomNames`, `ImageScaling`, `CaseFileLayout` y `NoirComponents`.
  - Las clases movidas, como `PlayableMatchController` y `LobbyRoster`, aparecen ya en su paquete nuevo.
  - Desaparecen las clases borradas: los dos diálogos sin uso, `MoveValidator`, `CardRenderer` y `PlayersCardsRenderer`.
- **Verificación:**
  - Javadoc termina con exit 0 y sin errores.
  - En una página sin cambios de código (`model/Actor.html`) solo cambia la fecha de generación.
  - Ninguna página menciona ya `ProfileStatisticsDialog` ni `activation/Screen/SettingsDialog`.
