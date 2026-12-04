@echo off
cd /d "%~dp0"
call scripts\package-windows.cmd
set "RESULT=%ERRORLEVEL%"
if "%RESULT%"=="0" (echo Build finished.) else (echo Build failed. See messages above.)
pause
exit /b %RESULT%
