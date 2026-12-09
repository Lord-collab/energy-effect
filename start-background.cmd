@echo off
rem Запуск MariaDB и API в фоне при входе в Windows.
start "" /min pwsh.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File "%~dp0start-all.ps1" -WatchDetached
