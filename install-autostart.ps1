# ============================================================================
# install-autostart.ps1 — автозапуск проекта при входе в Windows
#
# Зачем: чтобы после перезагрузки компьютера база данных и сервер API
# поднимались сами, и приложение на телефоне сразу работало.
#
# Создаёт запланированное задание Windows (при входе в систему), которое
# запускает start-all.ps1 в фоне. Задание выполняется от текущего
# пользователя, поэтому права администратора не нужны.
#
#     pwsh -File .\install-autostart.ps1           # установить
#     pwsh -File .\install-autostart.ps1 -Remove   # удалить
# ============================================================================

[CmdletBinding()]
param(
    [switch]$Remove,
    [string]$TaskName = "ЭнергоЭффект — база и сервер"
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$ProjectDir = $PSScriptRoot
$script = Join-Path $ProjectDir "start-all.ps1"

if (-not (Test-Path $script)) {
    throw "Не найден $script"
}

if ($Remove) {
    schtasks /Delete /TN $TaskName /F 2>&1 | Out-Null
    Write-Host "Задание «$TaskName» удалено." -ForegroundColor Yellow
    exit 0
}

$action = "pwsh.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$script`" -WatchDetached"

# Снимаем прежнее задание, если оно было.
schtasks /Delete /TN $TaskName /F 2>&1 | Out-Null

$isAdmin = ([Security.Principal.WindowsPrincipal] `
    [Security.Principal.WindowsIdentity]::GetCurrent()
    ).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)

if ($isAdmin) {
    # С правами администратора надёжнее всего — задание Windows:
    # оно запускается при каждом входе и не зависит ни от папки автозагрузки,
    # ни от прав вручную.
    $out = schtasks /Create /TN $TaskName /TR $action /SC ONLOGON /RL HIGHEST /F 2>&1 | Out-String
    if ($LASTEXITCODE -eq 0) {
        Write-Host "Задание «$TaskName» создано: при каждом входе в Windows" -ForegroundColor Green
        Write-Host "  действие: $action"
        schtasks /Run /TN $TaskName 2>&1 | Out-Null
        Write-Host "Проект запущен сейчас." -ForegroundColor Green
        exit 0
    }
    Write-Host "Не удалось создать задание: $out" -ForegroundColor Red
}

# Без прав администратора — ярлык в папке автозагрузки.
$startup = [Environment]::GetFolderPath("Startup")
$cmd = Join-Path $startup "ЭнергоЭффект.cmd"
@"
@echo off
pwsh.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File "$script"
"@ | Set-Content -Path $cmd -Encoding OEM
Write-Host "Создан файл автозагрузки: $cmd" -ForegroundColor Green
Write-Host "Процессы запускаются с разрывом от окна и переживают его закрытие." -ForegroundColor Cyan
exit 0
