@echo off
setlocal
if exist "%~dp0scripts\demo-launcher.local.cmd" call "%~dp0scripts\demo-launcher.local.cmd"
if not defined YIRI_PWSH set "YIRI_PWSH=C:\Program Files\PowerShell\7\pwsh.exe"
if not exist "%YIRI_PWSH%" (
  echo PowerShell 7 is required. See docs/local-demo-launcher.md.
  pause
  exit /b 1
)
"%YIRI_PWSH%" -NoProfile -File "%~dp0scripts\demo-control.ps1" -Action Start
if errorlevel 1 pause
endlocal
