# DeustoMurder — parche Bluetooth y App Builder
Base: main dbf5a9275b4ec6215a7b55807d9dfb3054ede05a; SHA-256 del ZIP original: 4d84aaac76228acd10481e506a27dfb41f60c27d44614e3138bc904a3b16949c.

Extraer el parche sobre la raíz de la segunda entrega, no sobre innerProy/src. Mantener el resto de los archivos. Guardar o revisar cambios locales antes de reemplazar archivos. El parche no contiene recursos, .git, bases de datos ni binarios.

## Windows (PowerShell desde el root)
1. Revisar duplicados con `py -3.12 .\tools\quarantine_sync_conflicts.py`.
2. Si la lista es correcta, `py -3.12 .\tools\quarantine_sync_conflicts.py --apply`. Solo mueve copias Java no versionadas con original versionado; conserva una copia fuera del proyecto.
3. Cerrar el juego y ejecutar `& "$HOME\.deustomurder\ble-venv\Scripts\python.exe" .\tools\bluetooth\diagnose_winrt.py`. Si el entorno no existe, ejecutar primero `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\bluetooth\setup-windows.ps1`.
4. Si el diagnóstico nativo pasa, probar app.Main en IntelliJ (Host Game → Bluetooth). Para empaquetar, ` .\scripts\package-windows.cmd`.

## macOS (zsh desde el root)
`python3 tools/quarantine_sync_conflicts.py` para revisar y `python3 tools/quarantine_sync_conflicts.py --apply` para mover las copias. Empaquetar mediante `sh scripts/package-macos.sh`. Los scripts shell se normalizan a LF y se añade .gitattributes. La instalación BLE sigue necesitando Python 3.12 y Git (y acceso inicial a internet).

## Cambios
- Eliminar consulta de radio WinRT innecesaria y bloqueante; mantener captura de errores y compatibilidad con las sobrecargas de PyWinRT. Acotar las etapas asíncronas WinRT y el diagnóstico independiente. Java espera como máximo 75 s tras arrancar el helper (setup inicial separado).
- Incluir cinco helpers de ejecución/diagnóstico en el directorio tools/bluetooth junto al JAR empaquetado. No se incrusta Python ni sus paquetes.
- Corregir finales de línea de scripts shell y ejecución del build desde package-common.sh sin depender de su permiso ejecutable.
- Script reversible de cuarentena para copias de conflictos de sincronización.

## Validación local (Linux, sin adaptador BLE)
- SHA-256 coincide con el de la segunda entrega.
- El árbol completo con las 14 copias de conflicto produce 20 errores javac. Excluyendo dichas copias, compilan las 397 clases/archivos Java fuente con JDK 21.
- BluetoothTransportTest, LobbyNetworkTest, AfkIntegrationTest y AfkGuestIntegrationTest: exit 0.
- 10 pruebas WinRT simuladas: OK; test_ble_bridge.py: OK (cuatro TCP locales con BLE simulado).
- Sintaxis Python y shell: OK. Cuarentena dry-run detecta 14 copias no versionadas, comprobadas contra el índice Git del ZIP.
- No se ejecutó PowerShell ni jpackage para Windows/macOS. No se probó publicidad BLE real ni interoperabilidad física. Si WinRT vuelve a indicar Aborted, el diagnóstico nativo debe proporcionar el error; no está resuelta ni certificada la causa de ese rechazo.
