# ============================================================================
#  deploy.ps1 - развернуть базу из changelog'ов Liquibase
#
#  Использование:
#     .\deploy.ps1                 # схема + наполнение
#     .\deploy.ps1 -Recreate       # снести базу и собрать заново
#     .\deploy.ps1 -SkipSeed       # только схема
#
#  Нужна запущенная MariaDB. Пути по умолчанию — из локальной установки
#  tools\, переопределяются параметрами -Liquibase и -Mysql.
# ============================================================================
[CmdletBinding()]
param(
    [switch]$Recreate,
    [switch]$SkipSeed,
    [string]$Liquibase = "$env:LOCALAPPDATA\PowerToys\Tools\liquibase\liquibase.bat",
    [string]$Mysql     = "$env:LOCALAPPDATA\PowerToys\Tools\mariadb-11.4.7-winx64\bin\mysql.exe"
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Push-Location (Join-Path $root "liquibase")
try {
    # Подключение задано только в liquibase.properties. Через --url передавать
    # нельзя: Liquibase 5 ломает адрес на символе '?' в query-параметрах.
    $url = ((Get-Content liquibase.properties) -match '^url=') -replace '^url=', ''
    $dbName = [regex]::Match($url, '://[^/]+/([^?]+)').Groups[1].Value
    if (-not $dbName) { throw "Не удалось прочитать имя базы из liquibase.properties" }

    if ($Recreate) {
        Write-Host "=== Удаляем базу $dbName ===" -ForegroundColor Yellow
        & $Mysql -u root -h 127.0.0.1 -e "DROP DATABASE IF EXISTS ``$dbName``;"
        if ($LASTEXITCODE -ne 0) { throw "Не удалось удалить базу $dbName" }
    }

    Write-Host "=== Схема ===" -ForegroundColor Cyan
    & $Liquibase update
    if ($LASTEXITCODE -ne 0) { throw "Liquibase update завершился с ошибкой" }

    if (-not $SkipSeed) {
        Write-Host "=== Наполнение ===" -ForegroundColor Cyan
        & $Liquibase --changelog-file=changelog-seed.xml update
        if ($LASTEXITCODE -ne 0) { throw "Liquibase seed завершился с ошибкой" }
    }
} finally {
    Pop-Location
}

Write-Host ""
Write-Host "Готово." -ForegroundColor Green
