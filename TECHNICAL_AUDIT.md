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
  - `ui ↔ activation`
  - `app ↔ activation`
  - `utils` → `EasterEgg`, `Networking`, `game`
  - `Networking ↔ ui`: **resuelto con ARQ-04**. Tras mover `PlayableMatchController`, `Networking` ya no importa nada de `ui` (comprobado con el análisis de imports); solo queda `ui → Networking`.
- **Consecuencias:** no hay capas reales, así que un cambio en la interfaz puede obligar a recompilar o romper la lógica. El dominio no se puede aislar ni empaquetar por separado.
- **Solución propuesta:** definir las capas `model → game → Networking/achievements → ui/activation → app` y romper primero los ciclos más baratos: ARQ-01 y ARQ-04.
- **Riesgo de regresión:** medio, si se hace por pasos.
- **Prioridad:** P1. **Requiere aprobación.**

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
  - `MainScreen.openConnection`: 289 líneas (L1045)
  - `GameActionsPanel.createSuggestionDialog`: 266 líneas (L884)
  - `BakerStreetDialog`: 234 líneas
  - `GameHistoryPanel`: 230 líneas
  - `BoardFactory.createRawRooms`: 187 líneas
  - `InGameScreen.defineScreenPanels`: 166 líneas
  - `ChatRenderer`: 163 líneas
  - `NoirActionButton.paintComponent`: 160 líneas. **Hecho (lote 12):** 30 líneas.
  - `RootTerminalDialog.authenticate`: 159 líneas
  - `CardRenderer.paintComponent`: 158 líneas. **Ya no aplica:** la clase se borró en el lote 7 (CC-06).
  - `CardInspectionOverlay.tick`: 150 líneas. **Hecho (lote 12):** 49 líneas.
- **Solución propuesta:** extraer métodos privados por bloque visual o lógico, sin cambiar el orden de pintado.
- **Riesgo de regresión:** bajo-medio.
- **Prioridad:** P2.
- **Estado (lote 12, aprobado):** 3 de 12 hechos. Ver CHANGELOG, lote 12.
  - **Método de verificación de los métodos de pintado:** se pinta el componente en una imagen en estados fijos (fijando por reflexión los campos de animación) antes y después del cambio, y se compara el SHA-256 de los píxeles. Las herramientas son desechables y no se añaden al repositorio.
  - **Conviene dejarlos como están:**
    - `BoardFactory.createRawRooms` es una tabla de datos del tablero; partirla no la hace más clara.
    - `MainScreen.ClientConnection` es una clase interna, no un método. Su tratamiento corresponde a ARQ-03.
  - **Necesitan antes una red de seguridad**, porque no tienen pruebas: `MainScreen.openConnection` (conexión de red), `RootTerminalDialog.authenticate` (autenticación) y los constructores de diálogos (`createSuggestionDialog`, `BakerStreetDialog`, `GameHistoryPanel`, `InGameScreen.defineScreenPanels`, `ChatRenderer`).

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
| PERF-02 | `game/turns/DicePathfinder.java` L230-263 | `collectRoomDestinations()` recorre la rejilla entera en cada búsqueda (posible). | Precalcular por tablero. | Bajo |
| PERF-03 | 50 métodos `paint*`/`draw*`/`render*`; p. ej. `AnimatedBackGround.paintThreshold` (24 asignaciones), `paintCourtyardLoading` (19), `NoirMenuSelector.renderMarker` (16), `LobbyScreen.paintComponent` (15) | Crean `Font`, `Color`, `Stroke` o gradientes en cada frame. Posible presión sobre el recolector; **no medido**. | Constantes `static final` donde los valores sean fijos. | Bajo |
| CC-03 | 21 `printStackTrace()` en 12 archivos (7 en `MainScreen`) | Mezclados con `System.err.println`; no hay un criterio de logging común, y la traza salía sin pasar por el `StartupHandler` de `app/StartupConsole`. | **Corregido:** `utils.AppLog.error(...)` sobre `java.util.logging`, que conserva la traza. | Nulo |
| CC-04 | `.DS_Store` en la raíz | Versionado aunque `.gitignore` lo excluye. | `git rm --cached .DS_Store`. **Corregido** (aprobado). | Nulo |
| CC-05 | `ui/settings/AnimationFrameRate.java` | Mantiene un registro global de Timers en un `WeakHashMap`, sin `stop()`. Verificado: es una fábrica y los Timers los paran sus dueños. Solo es una nota de diseño. | Ninguna por ahora. | — |

## 3. Áreas verificadas sin hallazgos

- **Deserialización de red** (`Networking/transport/PacketWire.java` L96-153): `ObjectInputFilter` con lista blanca por receptor, límites de profundidad, referencias, longitud de arrays y bytes, comprobación del tipo de paquete y plazos por trama.
- **Validación de acciones del cliente** (`GameServer.handleGameAction` L614-658 y manejadores): comprueba que el jugador se haya unido, su identidad, `matchId` y turno, la pausa de administración, el plazo, la refutación pendiente y la fase (`TurnRules`). Las distancias se recalculan en el servidor. Los paquetes heredados `PLAYER_MOVE` y `CARD_SHOW` se rechazan.
- **Desconexión durante la partida** (`GameServer.removeClient` L1693-1742): elimina al jugador, pasa el turno si era el suyo, cierra la partida si termina y resuelve la refutación pendiente.
- **Persistencia** (`utils/JDBC/DBManager.java`): try-with-resources, cierre del `PreparedStatement` si falla la asignación de parámetros, `CachedRowSet` desacoplado y SQL parametrizado. La única concatenación (`MigrationV2` L100) usa nombres de tabla internos.
- **Motor offline e IA** (`game/offline/LocalMatchEngine.java`): métodos sincronizados con revisión esperada y bucles de bots interrumpibles.
- **EDT frente a base de datos:** la UI no accede directamente a los DAO. Los diálogos revisados (`AchievementsDialog`, `ProfileAchievementPanel`, `InventoryDialog`) cargan con `SwingWorker`.
- **`Game`:** la lista de listeners es `CopyOnWriteArrayList` y los campos accesibles sin sincronizar son `final`.

## 4. Áreas no auditadas en profundidad

Ver «Problemas pendientes» en `IMPROVEMENT_PLAN.md`: audio, `EasterEgg`, comandos de administración, lógica de logros, cada Timer de las animaciones y un análisis cuantitativo de duplicación de código.

## 5. Pruebas de referencia

Las 12 pruebas sin interfaz gráfica pasan antes y después del lote 1. Detalle en `CHANGELOG_IMPROVEMENTS.md`.

## 6. Mediciones de rendimiento

No se hicieron. El repositorio incluye `tests/activation/Screen/Lobby/CourtyardBenchmark.java` y `mockClasses/testing/AnimationFrameRateMock.java`; deben usarse como referencia antes de aplicar PERF-01, PERF-02 o PERF-03.
