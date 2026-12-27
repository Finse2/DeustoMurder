# DeustoMurder — Plan de mejora

Basado en `TECHNICAL_AUDIT.md`. Va por lotes pequeños e independientes. Cada lote se compila, se prueba (las 12 pruebas sin interfaz gráfica) y se revisa su diff antes de pasar al siguiente.

## Lotes de bajo riesgo (sin aprobación de arquitectura)

| Lote | Hallazgo | Cambio | Verificación | Estado |
|---|---|---|---|---|
| 1 | ERR-01 | Registrar el fallo del `SwingWorker` en `InventoryDialog` | Compilación y 12 pruebas | **Hecho** |
| 2 | TEST-01 | `scripts/test.ps1` y `scripts/test.sh`: compilar `tests/` y ejecutar las pruebas sin interfaz gráfica | Ambos scripts 12/12, exit 0; con una prueba fallida, exit 1 | **Hecho** |
| 3 | ERR-03 | Llamar a `registerDiceRoll()` antes de `rollDice()` | Análisis de `Game.rollDice` | **Descartado:** `rollDice()` puede lanzar `IllegalStateException`; registrar primero dejaría el turno marcado como tirado sin dados. El orden actual es el seguro. |
| 4 | ERR-02 | `GameClient.disconnect()`: notificar al listener fuera del monitor | Análisis de `Client.closeBluetooth` | **Descartado:** un `connect()` podría colarse antes de la notificación y el `onDisconnected()` tardío cerraría el puente Bluetooth de la sesión nueva. La alternativa segura es un contador de generación de sesión; se aplicará solo si aparece un interbloqueo real. |
| 5 | CC-03 | Unificar `printStackTrace` | Revisión de los 21 sitios | **Descartado:** sin un logger, `printStackTrace` es lo único que conserva la traza. La propuesta pasa a ser un logger común (`java.util.logging`); requiere aprobación porque toca 11 archivos. |
| 5b | CC-03 | Logger común `utils.AppLog` (`java.util.logging`) en los 21 sitios con `printStackTrace` | 12/12 en `test.sh` y `test.ps1`; formato comprobado con y sin `StartupConsole` | **Hecho** (aprobado) |
| — | CC-02 | Eliminar la copia duplicada de `BluetoothBridge.java` en `assets/` | `cmp` (idéntico), sin referencias, 12/12 | **Hecho** (aprobado) |
| — | CC-04 | `git rm --cached .DS_Store` | `git status` | **Hecho** (aprobado) |
| 6 | PERF-01 | Caché de imágenes de cartas | Benchmark de la ruta de producción | **Descartado tras medir:** las imágenes ya están cacheadas en los enums de `AllPaths`; reconstruir una mano de 6 cartas cuesta unos 0,15 ms (mediana). Las clases señaladas eran código muerto (CC-06). |

## Requieren tu aprobación

| Hallazgo | Propuesta | Riesgo |
|---|---|---|
| CC-06 | Eliminar las dos clases muertas | **Hecho** (aprobado) |
| PERF-04 | Sin confirmar: el registro temporal se retiró sin llegar a ejecutar el juego real. Para retomarlo, reintroducir el registro (ver CHANGELOG, lote 7), ejecutar una partida y, si la carga ocurre en el EDT, precargar en segundo plano | Bajo |
| ARQ-01 y ARQ-05 | **Hecho** (lote 10): interfaz `BoardGrid`, rama del tablero retirada de `Game` y prueba de equivalencia cliente-servidor. `MoveValidator` (sin uso) borrado. Opcional: unificar el núcleo | Medio-alto |
| ARQ-04 | Mover `PlayableMatchController` a `ui.match` | **Hecho** (aprobado): el ciclo `Networking ↔ ui` queda roto |
| ARQ-02 | Romper ciclos entre paquetes siguiendo las capas `model → game → Networking → ui → app` | Medio |
| ARQ-03 | **Parcial** (lote 11): `AdminCommands` extraído y cubierto por `AdminCommandTest`. `SpectatorService` y `LobbyReturnCoordinator` se descartan por acoplamiento. Siguiente paso con beneficio real, pendiente de aprobación: extraer el estado de turno (temporizador, pausa, refutación) de `GameServer` | Alto si se hace de golpe |
| CC-01 | **Parcial** (lote 12): `NoirActionButton.paintComponent`, `CardInspectionOverlay.paintComponent` y `tick` hechos, con los píxeles verificados idénticos. Pendientes: los de diálogos y conexión, que necesitan antes una prueba. `BoardFactory.createRawRooms` y `ClientConnection` se dejan como están | Bajo-medio |

## Problemas pendientes (no auditados en profundidad)

- Audio (`ui/audio/MusicManager`, `AudioManager`): ciclo de vida de los `Clip` en cambios rápidos de pantalla.
- Cada uno de los 57 `Timer`: confirmar que se paran en `dispose()` o `removeNotify()`.
- `EasterEgg/*` y `administration/commands/*`.
- Lógica de logros (`achievements/*`): consistencia ante fallos parciales.
- Análisis cuantitativo de código duplicado (no se ejecutó ninguna herramienta de detección).
- Mediciones de CPU, RAM, FPS y latencia: no se hicieron.
