# ============================================================================
# stop-all.ps1 — остановка базы данных и сервера API проекта «ЭнергоЭффект»
#
#     pwsh -File .\stop-all.ps1
#
# Процессы запускаются скрыто и не привязаны к окну консоли, поэтому
# закрыть окно PowerShell не значит остановить проект. Этот скрипт
# останавливает всё явно.
# ============================================================================

[CmdletBinding()]
param(
    [switch]$KeepDatabase,
    [int]$Port = 8081
)

$ErrorActionPreference = "Continue"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

# Только свой сервер: основной проект на 8080 не трогаем.
Write-Host "Останавливаю сервер API на порту $Port…" -ForegroundColor Cyan
$conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
foreach ($c in $conn) {
    try {
        Stop-Process -Id $c.OwningProcess -Force -ErrorAction Stop
        Write-Host ("  остановлен сервер (PID {0})" -f $c.OwningProcess) -ForegroundColor DarkGray
    } catch {
        Write-Host ("  не удалось остановить сервер (PID {0}): {1}" -f $c.OwningProcess, $_.Exception.Message) -ForegroundColor Yellow
    }
}

if (-not $KeepDatabase) {
    Write-Host "Останавливаю MariaDB…" -ForegroundColor Cyan
    $m = Get-CimInstance Win32_Process -Filter "Name='mysqld.exe'" |
        Where-Object { $_.CommandLine -match "mariadb" }
    foreach ($p in $m) {
        try {
            Stop-Process -Id $p.ProcessId -Force -ErrorAction Stop
            Write-Host ("  остановлена MariaDB (PID {0})" -f $p.ProcessId) -ForegroundColor DarkGray
        } catch {
            Write-Host ("  не удалось остановить MariaDB: {0}" -f $_.Exception.Message) -ForegroundColor Yellow
        }
    }
}

Write-Host "Готово." -ForegroundColor Green
