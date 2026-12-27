# DeustoMurder — Auditoría técnica

- **Fecha:** 2026-12-27
- **Commit auditado:** `04d17ac`, el árbol de `main` tras el `git pull` del mismo día.
- **Herramientas:** grafo Graphify actualizado de forma incremental (8370 nodos, 24070 aristas, 408 comunidades), escaneos estáticos dirigidos y lectura del código fuente.
- **Alcance:** 401 archivos `.java` en `innerProy/src`, unas 141.000 líneas. `mockClasses` se excluye salvo donde se indica.

> Todos los hallazgos se verificaron contra el código fuente. Los problemas de rendimiento son **posibles**, no demostrados: no se hicieron mediciones (sección 6).

## 1. Resumen ejecutivo

El núcleo crítico está bien protegido:

- **Transporte:** filtro de deserialización con lista blanca, límites de tamaño y plazos de lectura.
- **Servidor autoritativo:** valida identidad, turno, `matchId`, fase y distancia.
- **JDBC:** try-with-resources y `CachedRowSet` desacoplados.
- **Motor offline:** concurrencia optimista por revisión.
- **Desconexiones:** se gestionan durante la partida.

No se encontraron defectos P0. Los riesgos principales son de **arquitectura y mantenibilidad**: clases enormes, dominio acoplado a Swing, ciclos entre paquetes y reglas duplicadas.

| Prioridad | Nº |
|---|---|
| P0 — Crítico | 0 |
| P1 — Alto | 3 |
| P2 — Medio | 7 (PERF-01 descartado; añadidos PERF-04 y CC-06) |
| P3 — Bajo | 8 |

## 2. Hallazgos

### P1 — Alto

#### ARQ-01 · El dominio depende de un componente Swing
- **Archivos:**
  - `game/core/Game.java` (L69, 259-266, 402-416, 508-570, 796, 1262)
  - `game/core/GameInitializer.java` (L111)
  - `game/turns/MoveValidator.java` (L26, 78-80)
  - `game/turns/DicePathfinder.java` (L44, 110-291)
- **Descripción:** `Game`, `MoveValidator` y `DicePathfinder` importan `ui.match.BoardLayout`, que hereda de `JPanel`. `Game` llama a `board.movePiece()`, `board.canMovePiece()` y `board.repaint()`.
- **Evidencia:** en producción nadie llama a `setBoard()`; solo lo hacen `InGameScreenMock`, `PlayableMatchMock` y `PlayableMatchMockTest`. Por eso `Game.board` siempre es `null` y gana la rama `serverMovementValidator`. La rama del tablero solo la ejercitan los mocks.
- **Consecuencias:** hay dos caminos de código para las mismas reglas, uno de ellos muerto en producción. El dominio no es testeable sin AWT, y existe el riesgo de mutar Swing fuera del EDT si alguien vuelve a conectar `setBoard`.
- **Solución propuesta:** extraer de `BoardLayout` una interfaz de solo lectura (`BoardQuery`: `getTileAt`, dimensiones) o usar `ServerMovementValidator` en todo el dominio. Después, retirar la rama del tablero de `Game` y adaptar los mocks.
- **Riesgo de regresión:** medio-alto. Afecta a los mocks de prueba y al resaltado de movimiento del cliente.
- **Prioridad:** P1. **Corregido** (aprobado, lote 10):
  - nueva interfaz de solo lectura `model/board/BoardGrid` (`getTileAt`, `COLUMNS`, `ROWS`, `contains`), que `BoardLayout` implementa;
  - `DicePathfinder` trabaja sobre `BoardGrid` y ya no importa `ui`;
  - `Game` pierde el campo `board`, `setBoard`, `getBoard` y `getMoveValidator`: valida y mueve siempre con `ServerMovementValidator`, que era la rama que ya se usaba en producción;
  - los dos repintados (eliminación y fin de partida) pasan por `setBoardChangeListener(Runnable)`, que los mocks conectan con `board::repaint`;
  - `GameInitializer` deja de construir `MoveValidator`.
  - `game/turns/MoveValidator.java`, sin uso, se borró (aprobado). Ni `game` ni `model` importan ya nada de `ui`.

#### ARQ-02 · Ciclos entre paquetes
- **Evidencia:** obtenida del análisis de imports. Graphify no detecta ciclos a nivel de archivo, pero sí existen a nivel de paquete:
  - `game ↔ ui`: **resuelto con ARQ-01**. `game` ya no importa nada de `ui`; solo queda `ui → game`.
  - `game ↔ Networking`
  - `utils ↔ game`
  - `Networking ↔ achievements`
  - `ui ↔ activation`: **resuelto (lote 13)**. `LobbyRoster` pasa de `activation.Screen.Lobby` a `ui.lobby`.
  - `app ↔ activation`
  - `utils` → `EasterEgg`, `Networking`, `game`
  - `Networking ↔ ui`: **resuelto con ARQ-04**. Tras mover `PlayableMatchController`, `Networking` ya no importa nada de `ui` (comprobado con el análisis de imports); solo queda `ui → Networking`.
- **Consecuencias:** no hay capas reales, así que un cambio en la interfaz puede obligar a recompilar o romper la lógica. El dominio no se puede aislar ni empaquetar por separado.
- **Solución propuesta:** definir las capas `model → game → Networking/achievements → ui/activation → app` y romper primero los ciclos más baratos: ARQ-01 y ARQ-04.
- **Riesgo de regresión:** medio, si se hace por pasos.
- **Prioridad:** P1. **Requiere aprobación.**
- **Estado (lote 13, aprobado):** de 15 ciclos se pasa a 13, recalculados con el análisis de imports.
  - **Resueltos:** `model ↔ utils`, porque los nombres de sala pasan a `model.board.RoomNames` y `AllPaths.BoardRooms` los reexpone como constantes, de modo que no cambia ningún llamador. También `ui ↔ activation`, con `LobbyRoster` movido a `ui.lobby`. Además se borra el `import achievements.AchievementType` sin uso de `AllPaths`.
  - **Quedan 13:**
    - `EasterEgg ↔ app/ui/utils`
    - `Networking ↔ achievements/administration/game/utils`
    - `achievements ↔ game/utils`
    - `activation ↔ app`
    - `administration ↔ app`
    - `app ↔ ui`
    - `game ↔ utils`
  - **No se rompen, a propósito:**
    - Los ciclos con `utils` vienen sobre todo de `utils/JDBC`, con 22 archivos y unos 32 importadores. Moverlo a un paquete `persistence` solo cambiaría el nombre del ciclo, porque `game` y `achievements` llaman a los DAO y los DAO dependen de ellos. La solución real es declarar interfaces de repositorio en el dominio, y eso es un cambio de diseño mayor.
    - Los ciclos con `app` vienen del *service locator* `ApplicationContext`, que usan `EasterEgg`, `administration` y `ui`. Romperlos obliga a inyectar dependencias por constructor en todas esas clases.
    - `game → Networking` existe porque `DeustoBotAdapter` usa `GameActionType` y `GameActionPacket`, y `ProfileMatchTracker` usa `GameOverPacket`. Romperlo exige mover esos tipos a un paquete de protocolo común.

#### ARQ-03 · God Classes
- **Evidencia:** número de líneas y grado en el grafo.

| Clase | Líneas | Responsabilidades mezcladas |
|---|---|---|
| `ui/match/inGameScreen/InGameScreen` | 3340 | Nodo más conectado del grafo (157 aristas): disposición, estado de partida, animaciones y red |
| `ui/chat/ChatRenderer` | 3203 | Renderizado, estado, 5 Timers |
| `activation/Screen/AnimatedBackGround/AnimatedBackGround` | 3182 | Carga de recursos, hilos, renderizado de escenas |
| `activation/Screen/MainScreen` | 2682 | Menú, ciclo de vida de la conexión (`ClientConnection`, 335 líneas; `openConnection`, 289 líneas) |
| `ui/match/PlayableMatchController` (antes en `Networking/match`) | 2535 | Controlador de partida: estado, red y presentación |
| `ui/match/BoardLayout` | 2354 | Modelo del tablero, renderizado y reglas |
| `Networking/server/GameServer` | 2144 (antes 2231) | Red, reglas, lobby, espectadores, bots, administración, temporizadores |
| `game/core/Game` | 1547 | 116 bloques `synchronized`; estado, reglas, historial, estadísticas |

- **Consecuencias:** cada cambio tiene mucho impacto, es difícil probar por partes y abundan los conflictos de merge.
- **Solución propuesta:** extracciones incrementales sin cambiar el comportamiento. Por ejemplo, en `GameServer`: `AdminCommandHandler` (L1273-1489), `SpectatorService` (L166-275) y `LobbyReturnCoordinator` (L1587-1675).
- **Riesgo de regresión:** alto si se hace de golpe; bajo por extracción mecánica.
- **Prioridad:** P1. **Requiere aprobación.**
- **Estado (lote 11, aprobado): primera extracción hecha en `GameServer`.**
  - **Red de seguridad primero:** nueva prueba `tests/Networking/server/AdminCommandTest`, que se pasó **antes** del cambio. Monta tres partidas reales por loopback y prueba cada comando de administración: validación de argumentos, `INSPECT_HAND` por ID y por nombre, `REVEAL_SOLUTION`, `PAUSE`/`RESUME`, `SET_TURN_TIME` en pausa y en marcha, `TELEPORT`, `SET_DICE` (la tirada siguiente suma lo fijado), y los finales `COLLAPSE`, `FORCE_WIN` y `KICK`.
  - **Extraído:** la parte sin estado del bloque de administración pasa a `Networking/server/AdminCommands` (validación de argumentos, búsqueda de jugador, listado de cartas y posición libre en una sala). `GameServer` pierde 87 líneas.
  - **Se queda en `GameServer`, a propósito:** el `switch` de `executeAdminCommand`, porque modifica más de diez campos del servidor (pausa, temporizador, refutación pendiente, `turnRules`, `remainingMoves`, clientes) bajo su monitor. Sacarlo obligaría a exponer ese estado, lo que empeora el diseño en lugar de mejorarlo.
  - **Descartado en este lote:**
    - `SpectatorService` (`handleSpectator`/`spectatorSnapshot`, L166-205): la admisión y la instantánea leen `activeGame`, `matchManager`, `clients` y el estado de pausa dentro del mismo `synchronized`.
    - `LobbyReturnCoordinator`: son solo dos campos, y la lógica depende de `clients` y `matchManager`. No hay prueba que lo cubra.
    En ambos casos la extracción movería código sin reducir el acoplamiento. El camino con beneficio real es separar primero el estado de turno (temporizador, pausa, refutación) en un objeto propio. Es un cambio mayor y necesita aprobación.
- **Estado (lote 13, aprobado): el reloj de turno sale de `GameServer`.**
  - Nueva clase de paquete `Networking/server/TurnClock`, que reúne la tarea programada, el plazo, la secuencia, el último segundo emitido, la duración y la pausa de administración.
  - `GameServer` pierde siete campos y 27 líneas netas, y la sincronización no cambia: `TurnClock` no es *thread-safe* a propósito y solo se usa bajo el monitor de `GameServer`. El `executor` sigue en `GameServer` porque lo comparte con el plazo de preparación.
  - **Red de seguridad:** `AdminCommandTest` gana una comprobación del vencimiento del reloj. Con `SET_TURN_TIME 5`, el turno debe avanzar solo antes de 9 s. Pasa contra el `GameServer` de `HEAD`, compilado aparte, y contra el nuevo.
  - **Siguen en `GameServer`:** la refutación pendiente y `MainScreen.ClientConnection`. Separarlas exige rediseñar su sincronización, no solo extraerlas.

### P2 — Medio

#### ARQ-04 · `PlayableMatchController` está en `Networking` pero es un controlador de UI
- **Archivo:** `Networking/match/PlayableMatchController.java`
- **Evidencia:** importa `ui.chat.Chat`, `ui.match.AccusationCard`, `BoardLayout`, `RefutationDialog`, `PlayersCardsRenderer` y `GameActionsPanel`, entre otras.
- **Solución propuesta:** moverlo a `ui.match`, o separar un adaptador de red de la lógica de presentación.
- **Riesgo de regresión:** bajo si solo se mueve el paquete.
- **Prioridad:** P2. **Corregido** (aprobado): movido con `git mv` a `ui/match/PlayableMatchController.java`. Se cambió el `package`, se quitaron 3 imports que pasaron a ser del mismo paquete y se actualizó el import de `MainScreen`. Separar el adaptador de red sigue siendo una mejora opcional.

#### ARQ-05 · Pathfinding duplicado entre cliente y servidor
- **Archivos:** `game/turns/DicePathfinder.java` (cliente, sobre `BoardLayout`) y `game/turns/ServerMovementValidator.java` (L199-350, servidor, sobre el modelo).
- **Evidencia:** las dos son búsquedas en anchura con las mismas reglas:
  - salir de una habitación cuesta 1;
  - entrar en una habitación cuesta +1;
  - las casillas ocupadas bloquean el paso;
  - la casilla de origen no es un destino válido.

  Se comprobó leyendo ambas implementaciones: **hoy son equivalentes**.
- **Consecuencias:** si cambian las reglas en una sola de ellas, el cliente resaltará casillas que el servidor rechaza.
- **Solución propuesta:** un único núcleo de búsqueda parametrizado por una interfaz de consulta del tablero, que encaja con ARQ-01.
- **Riesgo de regresión:** medio.
- **Estado (lote 10):** **mitigado, no unificado.** Los dos algoritmos siguen existiendo porque el cliente necesita la ruta completa para la animación y el servidor solo la distancia. A cambio, la nueva prueba `tests/game/turns/MovementEquivalenceTest` compara los dos en 1320 escenarios: cada casilla de salida válida (220), con y sin otras fichas bloqueando, con 1, 3 y 12 pasos. Exige las mismas casillas alcanzables y las mismas distancias. Hoy pasa, y fallará si alguien cambia las reglas en uno solo de ellos. Unificar el núcleo sigue siendo opcional.
- **Prioridad:** P2.

#### PERF-01 · Imagen de carta releída de disco en cada reconstrucción de la mano — **DESCARTADO tras medir**
- **Hipótesis original:** `ui/match/CardRenderer.java` (L68) lee la imagen de disco en el constructor, y `ui/match/PlayersCardsRenderer.refreshCards()` (L291) reconstruye todas las cartas en cada `addCard`.
- **Verificación:** esas dos clases **no se usan en producción** (ver CC-06). El juego y los mocks usan `ui.match.cardDisplayer.CardRenderer` y `ui.match.cardDisplayer.PlayersCardsRenderer`. `PlayableMatchController.decorateCards` (L400-452) les asigna con `setRenderImages` las imágenes ya cargadas en los enums `utils.AllPaths.DefaultCardModels.{Actors,Weapons,Rooms}Data`. Así, el constructor (L88-89) no toca el disco.
- **Medición:** benchmark fuera del repositorio, JDK 25, sin interfaz gráfica, 3 ejecuciones, 40 iteraciones (5 de calentamiento), construyendo en el EDT las 21 cartas decoradas:

| Métrica | Primera | Mediana | p90 | Máximo |
|---|---|---|---|---|
| Constructor `CardRenderer` por carta | 2,2-2,8 ms | 0,023-0,027 ms | 0,030-0,047 ms | 0,07-0,12 ms |
| Reconstrucción de una mano de 6 cartas | 13-17 ms | 0,14-0,16 ms | 0,18-0,28 ms | 0,4-0,7 ms |

- **Conclusión:** tras la primera construcción, que es calentamiento de la JVM y de clases, reconstruir la mano cuesta menos del 1 % de un frame a 60 FPS (16,7 ms). Una caché no aportaría una mejora medible, así que **no se aplica**.

#### PERF-04 · Carga inicial de las imágenes de cartas: unos 1,3 s (candidato, falta confirmar el hilo)
- **Archivo:** `utils/AllPaths.java`. Los enums `ActorsData` (L331), `WeaponsData` (L412) y `RoomsData` (L491) cargan sus imágenes al inicializarse la clase.
- **Medición:** 3 ejecuciones. La inicialización de `ActorsData` tarda 293-428 ms (incluye el arranque de `ImageIO`), la de `WeaponsData` 166-210 ms y la de `RoomsData` 940-976 ms. En total, unos 1,2-1,4 s, una sola vez por ejecución.
- **Riesgo:** si el primer acceso ocurre en el EDT, la interfaz se congelaría ese tiempo. Posibles primeros consumidores: `NoirAvatarRenderer` (L55), `TileAspect` (L204), `PlayableMatchController.decorateCards`, `InGameScreen`, `WinnerScreen` y `OfflineMatchScreen`. **No se ha verificado en ejecución en qué hilo ocurre**, ni si alguna pantalla de carga ya lo oculta.
- **Solución propuesta:** si se confirma, precargar los tres enums en segundo plano durante el arranque (`Class.forName` en un hilo daemon). No cambia el aspecto visual.
- **Riesgo de regresión:** bajo.
- **Prioridad:** P2 si se confirma que ocurre en el EDT. **Estado:** sin confirmar; el registro temporal se retiró sin llegar a medir en el juego real.

#### CC-06 · Renderizadores de cartas duplicados y muertos
- **Archivos:** `ui/match/CardRenderer.java` (639 líneas) y `ui/match/PlayersCardsRenderer.java` (522 líneas).
- **Evidencia:** no los referencia ninguna clase de producción ni de mocks, ni por import ni por nombre cualificado. Solo se referencian entre sí. Sus equivalentes en uso están en `ui/match/cardDisplayer/`.
- **Consecuencias:** 1161 líneas muertas con los mismos nombres de clase que las activas, lo que confunde (ya indujo la hipótesis errónea de PERF-01).
- **Solución propuesta:** eliminarlas. **Corregido** (aprobado): eliminadas con `git rm`; compilación y 12/12 OK.
- **Riesgo de regresión:** nulo; la compilación lo confirmará.
- **Prioridad:** P2. **Requiere aprobación** (borrado).

#### TEST-01 · Pruebas sin runner ni integración en el build
- **Evidencia:** las 18 pruebas son clases con `main()` en `tests/` y `mockClasses/testing/`, sin JUnit. `scripts/build.*` solo compila `innerProy/src`, de modo que `tests/` no se compila ni se ejecuta en el build.
- **Consecuencias:** las regresiones no se detectan automáticamente.
- **Solución propuesta:** añadir `scripts/test.ps1` y `scripts/test.sh` que compilen `tests/` y ejecuten las pruebas sin interfaz gráfica, comprobando el código de salida. No requiere dependencias nuevas.
- **Riesgo de regresión:** nulo.
- **Prioridad:** P2. **Corregido (lote 2).** La migración a JUnit sigue pendiente y es opcional.

#### CC-01 · Métodos excesivamente largos (13 de 150 líneas o más)
- **Evidencia:**
  - `CardInspectionOverlay.paintComponent`: 359 líneas (L934). **Hecho (lote 12):** 35 líneas.
  - `MainScreen.ClientConnection`: 335 líneas (L700)
  - `MainScreen.openConnection`: 289 líneas (L1045). **No se toca** (ver abajo).
  - `GameActionsPanel.createSuggestionDialog`: 266 líneas (L884). **Hecho (lote 13):** 100 líneas, con `createSuggestionFields` y `createSuggestionFooter` (118 líneas: los botones y la lógica de envío, sin cambios).
  - `BakerStreetDialog`: 234 líneas. **Hecho (lote 13):** 44 líneas, con `createHeader`, `createPlaque`, `createLetter` y `createFooter`.
  - `GameHistoryPanel`: 230 líneas. **Hecho (lote 13):** 19 líneas.
  - `BoardFactory.createRawRooms`: 187 líneas
  - `InGameScreen.defineScreenPanels`: 166 líneas. **Hecho (lote 13):** 25 líneas, con columna izquierda, tablero, columna derecha y pie.
  - `ChatRenderer`: 163 líneas. **Hecho (lote 13):** 25 líneas. También `BubbleRenderer.getListCellRendererComponent`, que tenía 230 líneas y no estaba en la lista original: ahora tiene 30.
  - `NoirActionButton.paintComponent`: 160 líneas. **Hecho (lote 12):** 30 líneas.
  - `RootTerminalDialog.authenticate`: 159 líneas. **No se toca** (ver abajo).
  - `CardRenderer.paintComponent`: 158 líneas. **Ya no aplica:** la clase se borró en el lote 7 (CC-06).
  - `CardInspectionOverlay.tick`: 150 líneas. **Hecho (lote 12):** 49 líneas.
- **Solución propuesta:** extraer métodos privados por bloque visual o lógico, sin cambiar el orden de pintado.
- **Riesgo de regresión:** bajo-medio.
- **Prioridad:** P2.
- **Estado (lote 13, aprobado):** 9 de 12 hechos, 1 ya no aplica y 2 se dejan sin tocar a propósito. Ver CHANGELOG, lotes 12 y 13.
  - **Método de verificación de los métodos de pintado:** se pinta el componente en una imagen en estados fijos (fijando por reflexión los campos de animación) antes y después del cambio, y se compara el SHA-256 de los píxeles. Las herramientas son desechables y no se añaden al repositorio.
  - **Conviene dejarlos como están:**
    - `BoardFactory.createRawRooms` es una tabla de datos del tablero; partirla no la hace más clara.
    - `MainScreen.ClientConnection` es una clase interna, no un método. Su tratamiento corresponde a ARQ-03.
  - **Método de verificación de los constructores de interfaz (lote 13):**
    - Se compila la versión anterior y la nueva en dos *class loaders* separados.
    - Se monta cada escenario en una ventana real y se comparan el SHA-256 de los píxeles y un volcado del árbol de componentes: clase, límites, visibilidad, fuente, colores, borde, textos, *tooltips*, número de listeners y *layout*.
    - Las partes que dependen del reloj se fijan o se enmascaran: fechas fijas en el historial y la animación de las pestañas del chat.
    - `InGameScreen` solo se compara por árbol (658 componentes), porque tiene animaciones activas.
    - Control negativo: cambiar una letra de un texto da 4 diferencias.
    - En la sugerencia se comprobó además el comportamiento en ambas versiones: el botón solo se habilita con sospechoso y arma, al enviar se invoca el *callback* y el diálogo se cierra.
  - **Se dejan sin tocar, a propósito:**
    - `MainScreen.openConnection` (conexión de red) y `RootTerminalDialog.authenticate` (credenciales en un `SwingWorker`).
    - No hay ninguna prueba que los cubra, y una red de seguridad útil exige un servidor y un servicio de administración simulados.
    - Partirlos sin ella sería un riesgo en código sensible, sin beneficio funcional.

#### CC-02 · Copia duplicada y versionada de un archivo fuente
- **Archivo:** `assets/innerProy/src/Networking/bluetooth/BluetoothBridge.java`
- **Evidencia:** es idéntico a `innerProy/src/Networking/bluetooth/BluetoothBridge.java` (comprobado con `diff`). Ningún script de build lo referencia.
- **Consecuencias:** es una copia muerta que confunde a quien busca en el código y a herramientas como Graphify, que lo indexa.
- **Solución propuesta:** eliminarlo.
- **Riesgo de regresión:** nulo.
- **Prioridad:** P2. **Corregido** (aprobado): eliminado con `git rm`.

### P3 — Bajo

| ID | Archivo / líneas | Descripción y evidencia | Solución | Riesgo |
|---|---|---|---|---|
| ERR-01 | `ui/cosmetics/InventoryDialog.java` L56 | `done()` tragaba cualquier excepción del `SwingWorker` (`catch(Exception ignored){}`); un fallo al verificar el inventario no dejaba rastro. | Registrar el error y restaurar el flag de interrupción. **Corregido (lote 1).** | Nulo |
| ERR-02 | `Networking/client/GameClient.java` L211-233 | `disconnect()` invoca `listener.onDisconnected()` con el monitor de `GameClient` tomado. Los listeners actuales (`MainScreen` L1746, `Client` L191) no bloquean y usan `invokeLater`, así que **no hay interbloqueo demostrado**; es un riesgo latente si un listener futuro llama a `invokeAndWait`. | Notificar fuera del monitor **no es seguro**: `Client.onDisconnected` llama a `closeBluetooth()`, que hace `getAndSet(null)`, y cerraría el puente de una sesión nueva. Si hiciera falta, usar un contador de generación de sesión. | Medio |
| ERR-03 | `Networking/server/GameServer.java` L718-724 | `rollDice()` y el consumo de `adminNextDice` ocurren antes de `registerDiceRoll()`. La rama `false` es inalcanzable, porque la misma comprobación se hace bajo el mismo monitor. **Reevaluado:** `Game.rollDice` (L321-343) puede lanzar `IllegalStateException`, así que el orden actual es el seguro. | Ninguna. | — |
| PERF-02 | `game/turns/DicePathfinder.java` L230-263 | `collectRoomDestinations()` recorre la rejilla entera en cada búsqueda. **Medido (lote 13):** con 12 pasos, en las 180 casillas de pasillo, una búsqueda cuesta 0,04-0,22 ms y `collectRoomDestinations` unos 0,01 ms. | **Descartado:** el coste es despreciable. | — |
| PERF-03 | 50 métodos `paint*`/`draw*`/`render*`; p. ej. `AnimatedBackGround.paintThreshold` (24 asignaciones), `paintCourtyardLoading` (19), `NoirMenuSelector.renderMarker` (16), `LobbyScreen.paintComponent` (15) | Crean `Font`, `Color`, `Stroke` o gradientes en cada frame. **Medido (lote 13)** con `CourtyardBenchmark` a 1280×900, dos ejecuciones: el fotograma en reposo con efectos cuesta 4,3-4,7 ms de media (p95 8,3-8,7 ms) y como mucho 1 de 240 supera los 16,7 ms. | **Baja prioridad:** el fotograma usa aproximadamente una cuarta parte del presupuesto, así que no compensa cambiarlo sin un perfil que señale un método concreto. | Bajo |
| CC-03 | 21 `printStackTrace()` en 12 archivos (7 en `MainScreen`) | Mezclados con `System.err.println`; no hay un criterio de logging común, y la traza salía sin pasar por el `StartupHandler` de `app/StartupConsole`. | **Corregido:** `utils.AppLog.error(...)` sobre `java.util.logging`, que conserva la traza. | Nulo |
| CC-04 | `.DS_Store` en la raíz | Versionado aunque `.gitignore` lo excluye. | `git rm --cached .DS_Store`. **Corregido** (aprobado). | Nulo |
| ACH-01 | `achievements/AchievementService.completeMatch` L100-132 | Hace tres escrituras independientes: estadísticas, logros derivados de estadísticas y premio de partida. Si una se confirma y otra posterior falla, la excepción descarta la lista de desbloqueos ya detectados y la repetición ya no ve cambio de nivel. **Impacto:** solo se pierde la línea `[ACHIEVEMENT UNLOCKED]` del log, porque ninguna clase de `ui` ni de `activation` consume `AchievementUnlock`, y el nivel queda bien guardado. | Ninguna mientras los desbloqueos no se muestren al usuario. Si algún día se muestran, habrá que calcularlos comparando con el último nivel notificado y no dentro de la llamada. | — |
| ACH-02 | `achievements/PendingAchievementStore.enqueue` L78-90 | Si el contador `receipt.order` se corrompe, `enqueue` lanza `Invalid receipt counter` en cada partida siguiente. `MainScreen` muestra «PROGRESS NOT SAVED» y ese progreso se pierde, porque no hay recibo, y no se repara solo. Es improbable, ya que se escribe de forma atómica y con suma de comprobación. | **Corregido (lote 15, aprobado).** El siguiente orden es el máximo entre el contador, si es válido, y el mayor `order` de los recibos legibles. Un contador dañado se reconstruye y se avisa en el log. Cubre también un caso que no estaba documentado: si faltaba el contador, un recibo nuevo recibía el orden 1 y se adelantaba a los pendientes. | Bajo |
| DUP-01 | `ui/match/AccusationCard.java` L127-312 y `ui/match/DetectiveCard.java` L115-304 | La copia más grande del proyecto: 84 líneas significativas en cada clase. `createPlayerPanel` es idéntico salvo por los comentarios (33 líneas), y también se repiten partes de la cabecera del constructor y de `addSection`. Las dos clases se usan. | **Corregido (lote 17, aprobado).** Nuevo `ui/match/CaseFileLayout`, de paquete, con el papel, el *scroll*, el panel del investigador (cada tarjeta pasa su insignia y su color), la rejilla de opciones y el armazón de sección (cabecera, relleno de la última fila y separación). Cada tarjeta conserva su lógica de selección. | Bajo |
| DUP-02 | `activation/Screen/MainScreen.java` L1696 y `ui/match/inGameScreen/InGameScreen.java` L2903 | `resizeIfNecessary(BufferedImage, int)` está copiado de forma idéntica (14 líneas). | **Corregido (lote 17, aprobado).** Movido sin cambios a `ui/ImageScaling.resizeIfNecessary`. | Bajo |
| DUP-03 | `ui/history/CaseSummaryDialog.java` L698-754 y `ui/profile/ProfileDialog.java` L738-779 | `createSectionTitle` y los ayudantes de estilo que le siguen están copiados (20 líneas). Hay copias menores en `NoirCheckBox`/`NoirRadioButton` (11) y `ProfileStatisticsDialog`/`SettingsDialog.createButton` (16). | **Corregido (lote 18, aprobado).** Nuevo `ui/noir/NoirComponents` con `sectionTitle` (cada diálogo pasa su fuente), `divider` y `styleToggle` (estilo común de las casillas y los botones de radio, con su altura). `createButton` no se toca: `ProfileStatisticsDialog` y `activation/Screen/SettingsDialog` no se usaban en ningún sitio y se **borran en el lote 19 (aprobado)**. | Bajo |
| CC-05 | `ui/settings/AnimationFrameRate.java` | Mantiene un registro global de Timers en un `WeakHashMap`, sin `stop()`. Verificado: es una fábrica y los Timers los paran sus dueños. Solo es una nota de diseño. | Ninguna por ahora. | — |

## 3. Áreas verificadas sin hallazgos

- **Deserialización de red** (`Networking/transport/PacketWire.java` L96-153): `ObjectInputFilter` con lista blanca por receptor, límites de profundidad, referencias, longitud de arrays y bytes, comprobación del tipo de paquete y plazos por trama.
- **Validación de acciones del cliente** (`GameServer.handleGameAction` L614-658 y manejadores): comprueba que el jugador se haya unido, su identidad, `matchId` y turno, la pausa de administración, el plazo, la refutación pendiente y la fase (`TurnRules`). Las distancias se recalculan en el servidor. Los paquetes heredados `PLAYER_MOVE` y `CARD_SHOW` se rechazan.
- **Desconexión durante la partida** (`GameServer.removeClient` L1693-1742): elimina al jugador, pasa el turno si era el suyo, cierra la partida si termina y resuelve la refutación pendiente.
- **Persistencia** (`utils/JDBC/DBManager.java`): try-with-resources, cierre del `PreparedStatement` si falla la asignación de parámetros, `CachedRowSet` desacoplado y SQL parametrizado. La única concatenación (`MigrationV2` L100) usa nombres de tabla internos.
- **Motor offline e IA** (`game/offline/LocalMatchEngine.java`): métodos sincronizados con revisión esperada y bucles de bots interrumpibles.
- **EDT frente a base de datos:** la UI no accede directamente a los DAO. Los diálogos revisados (`AchievementsDialog`, `ProfileAchievementPanel`, `InventoryDialog`) cargan con `SwingWorker`.
- **`Game`:** la lista de listeners es `CopyOnWriteArrayList` y los campos accesibles sin sincronizar son `final`.
- **Logros ante fallos parciales** (revisado en el lote 14, solo leyendo el código):
  - **Recibo en disco:** el resultado se guarda antes de tocar la base de datos (`MainScreen` L1821). Se escribe en un archivo temporal con `force(true)` y luego `ATOMIC_MOVE`; un recibo idéntico se ignora y uno conflictivo se rechaza.
  - **Orden:** la cola sigue un contador durable, no el reloj de cada anfitrión. Un recibo fallido bloquea los posteriores (`AchievementRecoveryService.recover` L126-135) y uno dañado bloquea la cola sin aplicar nada.
  - **Cada paso es atómico:** rqlite no admite transacciones de varias sentencias (`DatabaseService.executeTransaction` L258). Por eso cada escritura es una sola sentencia, y el *trigger* `AFTER INSERT` aplica el efecto en esa misma sentencia: `trg_network_match_statistics` (MigrationV8) y `trg_apply_achievement_match_award` (MigrationV7).
  - **Cada paso es idempotente:**
    - Estadísticas y premio usan `ON CONFLICT(match_id, player_id) DO NOTHING`, y un duplicado con datos distintos se rechaza.
    - El historial detecta la partida repetida antes de insertar (`processMatch` L336-366).
    - Los logros derivados de estadísticas y el coleccionista guardan un progreso absoluto recalculado.
    - Un fallo entre `updateProgress` y `evaluateAndUnlock` se recupera solo, porque el nivel se compara con el guardado.
  - **Reintento:** cada 15 s, más uno al arrancar (`ApplicationContext` L178 y L199).
  - **Limitaciones:**
    - En Windows no se puede hacer `fsync` del directorio, así que un renombrado no está garantizado ante un corte de luz. Es un límite de la plataforma.
    - Ver ACH-01 y ACH-02.

## 4. Áreas no auditadas en profundidad

Ver «Problemas pendientes» en `IMPROVEMENT_PLAN.md`.

**Segunda pasada (lote 13), solo análisis estático:**
- **Timers:** hay 60 `new Timer(` en 43 archivos y 11 clases usan la fábrica `AnimationFrameRate.timer`. Toda clase que crea un Timer tiene al menos un `stop()`, salvo la propia fábrica (CC-05) y `TableAnimationTiming`, que solo delega en ella. Esto no demuestra que cada `stop()` se alcance en todos los caminos.
- **Audio:**
  - `AudioManager` cierra el `Clip` en `finally` si no llega a registrarse, libera el semáforo `availableSounds` y suelta los clips en bucle al recibir `STOP` o `CLOSE`.
  - `MusicManager`, `NoirMenuSelector`, `StartupIntro` y `AnimatedBackGround` cierran sus clips, también si la pantalla se descarta durante la carga.
  - No se encontraron fugas.
- La lógica de logros se revisó en el lote 14 (sección 3).

**Duplicación de código (lote 16):**
- **Método:** un detector desechable de copias exactas, que no se añade al repositorio. Quita comentarios y espacios, ignora las líneas triviales (llaves, `import`, anotaciones) y busca ventanas de 8 líneas significativas repetidas, que luego une en bloques.
- **Resultados:**

  | Código | Líneas significativas | Duplicadas | Porcentaje |
  |---|---|---|---|
  | `innerProy/src` | 63.476 | 1.770 | 2,8 % |
  | Producción (sin `mockClasses`) | 53.727 | 1.113 | 2,1 % |
  | `mockClasses` | 9.749 | 657 | 6,7 % |
  | `tests/` | — | 0 | 0 % |

  - Con ventanas de 15 líneas, la duplicación baja a 511 líneas (0,8 %).
  - **Tras el lote 17** (DUP-01 y DUP-02 corregidos), la de producción baja de 1.113 a 917 líneas (1,7 %).
  - **Tras el lote 18** (DUP-03), baja a 857 líneas (1,6 %).
  - Por paquete: `utils` 5,8 % (sobre todo migraciones), `administration` 4,0 %, `ui` 2,0 %, `activation` 1,5 %, `game` y `EasterEgg` 1,0 %, `Networking` 0,8 %, `achievements` 0,7 %, `model` y `app` 0 %.
- **Clasificación:**
  - **Hallazgos:** DUP-01, DUP-02 y DUP-03 (tabla P3).
  - **Aceptables:**
    - Las migraciones (`MigrationV2/V3/V7/V8` y `DatabaseInitializer`) repiten SQL a propósito. Una migración es historia inmutable y no debe depender de código compartido que pueda cambiar.
    - Las consultas `SELECT` repetidas dentro de `AchievementDAO`, `PlayerDAO`, `SettingsDAO` y `MatchDAO` (10-17 líneas) se podrían compartir con una constante, pero el beneficio es pequeño.
    - `AdminPermission` frente a `PermissionManager` es la lista del enum frente a la asignación por rol: son datos, no lógica.
    - Las sobrecargas del constructor de `GameOverPacket`.
  - **Pruebas y mocks:** comparten métodos auxiliares copiados, por ejemplo `AfkIntegrationTest` y `AfkGuestIntegrationTest`. No afecta a producción.
- **Límite:** solo detecta copias exactas. Una segunda pasada que normaliza identificadores y literales también encuentra copias renombradas, pero da sobre todo falsos positivos estructurales: la tabla de salas de `BoardFactory`, las constantes de `NoirTheme` y los mapeos de filas de los DAO. No añadió hallazgos nuevos.

## 5. Pruebas de referencia

Las 12 pruebas sin interfaz gráfica pasaban antes y después del lote 1. Desde el lote 11 son 14 (`MovementEquivalenceTest` y `AdminCommandTest`), y pasan las 14 al cerrar el lote 13 con `test.sh` y `test.ps1`. Detalle en `CHANGELOG_IMPROVEMENTS.md`.

## 6. Mediciones de rendimiento

- **PERF-01:** las imágenes de cartas ya estaban cacheadas. Reconstruir una mano de 6 cartas cuesta unos 0,15 ms (lote 6).
- **PERF-02:** 0,04-0,22 ms por búsqueda (lote 13).
- **PERF-03:** escena del patio a 1280×900. En reposo con efectos, 4,3-4,7 ms de media; en llegada, 1,6-2,0 ms. La memoria retenida tras construir la escena sube 183,5 MiB y llega a unos 272 MiB al visitar los seis roles (lote 13).
- **PERF-04:** no se puede confirmar sin una partida real.
- **No medidos:** la latencia de red y la CPU de una partida completa.
