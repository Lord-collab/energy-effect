# ============================================================================
# start-mariadb.ps1 — запуск и контроль портативной MariaDB
# Проект «ЭнергоЭффект»
#
# Зачем: портативная MariaDB не ставится как служба Windows, поэтому после
# перезагрузки компьютера и при аварийном завершении процесса сервер БД
# молча не поднимается. Приложение в этом случае показывает пустые экраны.
# Скрипт поднимает сервер и следит за ним.
#
# Использование:
#   pwsh -File .\db\start-mariadb.ps1            # поднять, если не работает
#   pwsh -File .\db\start-mariadb.ps1 -Watch     # поднять и следить (в фоне)
#
# Или вручную:
#   Start-Process "…\Tools\mariadb-11.4.7-winx64\bin\mysqld.exe" `
#     -ArgumentList "--defaults-file=…\Tools\mariadb-11.4.7-winx64\my.ini" -WindowStyle Hidden
# ============================================================================

[CmdletBinding()]
param(
    [switch]$Watch,
    [int]$CheckSeconds = 10,
    [string]$MysqlDir = "C:\Users\Lenovo\AppData\Local\PowerToys\Tools\mariadb-11.4.7-winx64"
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$exe    = Join-Path $MysqlDir "bin\mysqld.exe"
$ini    = Join-Path $MysqlDir "my.ini"
$client = Join-Path $MysqlDir "bin\mysql.exe"

function Test-Server {
    if (-not (Test-Path $client)) { return $false }
    try {
        $out = & $client -u energy -penergy -h 127.0.0.1 -P 3306 `
            --connect-timeout=3 -e "SELECT 1;" 2>&1 | Out-String
        return ($LASTEXITCODE -eq 0)
    } catch {
        return $false
    }
}

function Start-Server {
    if (-not (Test-Path $exe)) { throw "Не найден mysqld.exe: $exe" }
    Write-Host ("[{0}] Поднимаю MariaDB…" -f (Get-Date -Format "HH:mm:ss"))
    Start-Process $exe -ArgumentList "--defaults-file=$ini" -WindowStyle Hidden
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Server) {
            Write-Host ("[{0}] MariaDB готова." -f (Get-Date -Format "HH:mm:ss"))
            return $true
        }
    }
    Write-Host ("[{0}] MariaDB не поднялась за 30 секунд." -f (Get-Date -Format "HH:mm:ss")) -ForegroundColor Red
    return $false
}

if (-not (Test-Server)) {
    Start-Server | Out-Null
}

if (-not $Watch) {
    if (Test-Server) { Write-Host "MariaDB работает." -ForegroundColor Green }
    exit 0
}

# --- Режим наблюдателя: поднимаем сервер, если он упал ---
Write-Host "Режим наблюдателя: контролирую MariaDB (Ctrl+C для выхода)." -ForegroundColor Cyan
while ($true) {
    if (-not (Test-Server)) {
        Write-Host ("[{0}] MariaDB не отвечает — перезапускаю…" -f (Get-Date -Format "HH:mm:ss")) -ForegroundColor Yellow
        Start-Server | Out-Null
    }
    Start-Sleep -Seconds $CheckSeconds
}
