# DeustoMurder — Plan de mejora

Basado en `TECHNICAL_AUDIT.md`. Va por lotes pequeños e independientes. Cada lote se compila, se prueba (las pruebas sin interfaz gráfica, 14 desde el lote 11) y se revisa su diff antes de pasar al siguiente.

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
| 13 | PERF-02, PERF-03 | Medir antes de tocar | Microbenchmark de `DicePathfinder` y `CourtyardBenchmark` (dos ejecuciones) | **Descartado PERF-02:** 0,04-0,22 ms por búsqueda. **PERF-03 a baja prioridad:** 4,3-4,7 ms por fotograma de media, de un presupuesto de 16,7 ms |

## Requieren tu aprobación

| Hallazgo | Propuesta | Riesgo |
|---|---|---|
| CC-06 | Eliminar las dos clases muertas | **Hecho** (aprobado) |
| PERF-04 | Sin confirmar: el registro temporal se retiró sin llegar a ejecutar el juego real. Para retomarlo, reintroducir el registro (ver CHANGELOG, lote 7), ejecutar una partida y, si la carga ocurre en el EDT, precargar en segundo plano | Bajo |
| ARQ-01 y ARQ-05 | **Hecho** (lote 10): interfaz `BoardGrid`, rama del tablero retirada de `Game` y prueba de equivalencia cliente-servidor. `MoveValidator` (sin uso) borrado. Opcional: unificar el núcleo | Medio-alto |
| ARQ-04 | Mover `PlayableMatchController` a `ui.match` | **Hecho** (aprobado): el ciclo `Networking ↔ ui` queda roto |
| ARQ-02 | **Parcial** (lote 13): de 15 ciclos se pasa a 13. Se resuelven `model ↔ utils` (`RoomNames`) y `ui ↔ activation` (`LobbyRoster` a `ui.lobby`). Los que quedan (`utils/JDBC`, el *service locator* `ApplicationContext` y los paquetes de protocolo) necesitan un rediseño: interfaces de repositorio en el dominio e inyección por constructor. Mover `JDBC` a otro paquete solo renombraría el ciclo | Medio |
| ARQ-03 | **Parcial** (lotes 11 y 13): `AdminCommands` y `TurnClock` (reloj y pausa del turno) extraídos de `GameServer` y cubiertos por `AdminCommandTest`, que ahora incluye el vencimiento del reloj. Siguen dentro la refutación pendiente y `MainScreen.ClientConnection`, que exigen rediseñar su sincronización | Alto |
| CC-01 | **Hecho en lo razonable** (lotes 12 y 13): 9 métodos partidos y verificados idénticos, por píxeles o por árbol de componentes. Se dejan sin tocar `createRawRooms` (tabla de datos), `ClientConnection` (es una clase), `openConnection` y `authenticate` (red y credenciales sin pruebas) | Bajo |

## Problemas pendientes (no auditados en profundidad)

- Audio: **revisado en estático (lote 13)**, sin fugas encontradas. Falta probar en ejecución los cambios rápidos de pantalla.
- Timers: **revisados en estático (lote 13)**. Toda clase con Timer tiene un camino de `stop()`; no se ha probado que se alcance en todos los casos.
- `EasterEgg/*` y `administration/commands/*`.
- Lógica de logros: **revisada (lote 14)**. Es consistente ante fallos parciales. Hallazgos menores ACH-01 (aviso de desbloqueo perdido, solo en el log) y ACH-02 (contador de recibos dañado; **corregido en el lote 15**). La prueba con base de datos real, `mockClasses/AchievementRecoveryMock`, no se ejecutó: escribe en la base de datos local configurada.
- Código duplicado: **analizado (lote 16)**. Un 2,1 % en producción. DUP-01 (`AccusationCard`/`DetectiveCard`) y DUP-02 (`resizeIfNecessary`) **corregidos en el lote 17**, con lo que baja al 1,7 %. DUP-03 **corregido en el lote 18** (1,6 %). Queda la propuesta de borrar dos diálogos sin uso (`ProfileStatisticsDialog` y `activation/Screen/SettingsDialog`), pendiente de aprobación.
- Mediciones: PERF-02 y PERF-03 medidas (lote 13; ver la sección 6 de `TECHNICAL_AUDIT.md`). Faltan la latencia de red y la CPU de una partida completa, y PERF-04, que necesita una partida real.
