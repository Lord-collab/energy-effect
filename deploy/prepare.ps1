# prepare.ps1 — собрать папку deploy для отправки на VPS.
#
# Что делает:
#   1. собирает сервер (:server:installDist);
#   2. копирует готовый сервер в deploy\api;
#   3. копирует changelog'и Liquibase и JDBC-драйвер в deploy\liquibase;
#   4. создаёт deploy\.env со случайными паролями, если его ещё нет.
#
# После этого папку deploy можно целиком скопировать на сервер:
#   scp -r deploy root@<ip>:/opt/energy-effect
#
# Запуск:  pwsh -File .\deploy\prepare.ps1

param(
    [string]$ProjectDir = (Split-Path -Parent $PSScriptRoot),
    [string]$Gradle = ".\gradlew.bat"
)

$ErrorActionPreference = "Stop"
$deployDir = $PSScriptRoot
$apiDir = Join-Path $deployDir "api"
$liquibaseDir = Join-Path $deployDir "liquibase"

Write-Host "1/4 Собираю сервер..."
Push-Location $ProjectDir
try {
    & $Gradle ":server:installDist" "--console=plain" "-q"
    if ($LASTEXITCODE -ne 0) { throw "Сборка сервера не удалась" }
} finally {
    Pop-Location
}

Write-Host "2/4 Копирую сервер в deploy\api..."
$built = Join-Path $ProjectDir "server\build\install\server"
if (-not (Test-Path $built)) { throw "Нет папки $built — сборка не создала дистрибутив" }
if (Test-Path $apiDir) { Remove-Item $apiDir -Recurse -Force }
Copy-Item $built $apiDir -Recurse

Write-Host "3/4 Копирую changelog'и Liquibase в deploy\liquibase..."
$changelogs = Join-Path $ProjectDir "db\liquibase"
if (-not (Test-Path $changelogs)) { throw "Нет папки $changelogs" }
if (Test-Path $liquibaseDir) { Remove-Item $liquibaseDir -Recurse -Force }
Copy-Item $changelogs $liquibaseDir -Recurse

# В образе liquibase нет драйвера MariaDB — кладём рядом с changelog'ами.
$driver = Get-ChildItem (Join-Path $env:LOCALAPPDATA "PowerToys\Tools\liquibase\lib") `
    -Filter "mariadb-java-client-*.jar" | Select-Object -First 1
if (-not $driver) { throw "Нет JDBC-драйвера MariaDB в Tools\liquibase\lib" }
New-Item -ItemType Directory -Force -Path (Join-Path $liquibaseDir "lib") | Out-Null
Copy-Item $driver.FullName (Join-Path $liquibaseDir "lib") -Force

Write-Host "4/4 Проверяю .env..."
$envFile = Join-Path $deployDir ".env"
if (-not (Test-Path $envFile)) {
    $random = {
        param($n)
        -join ((48..57) + (65..90) + (97..122) | Get-Random -Count $n | ForEach-Object { [char]$_ })
    }
    $content = Get-Content (Join-Path $deployDir ".env.example") -Raw
    $content = $content -replace "change-me-root-password", (& $random 24)
    $content = $content -replace "change-me-app-password", (& $random 24)
    $content = $content -replace "change-me-random-48-characters", (& $random 48)
    # WriteAllText: без BOM, иначе docker compose не разберёт первую строку.
    [System.IO.File]::WriteAllText(
        $envFile, $content, (New-Object System.Text.UTF8Encoding($false))
    )
    Write-Host "    создан deploy\.env со случайными паролями"
} else {
    Write-Host "    deploy\.env уже есть — не трогаю"
}

$size = [math]::Round(
    (Get-ChildItem $deployDir -Recurse -File | Measure-Object Length -Sum).Sum / 1MB, 1
)
Write-Host ""
Write-Host "Готово: $deployDir ($size МБ)"
Write-Host "Дальше: scp -r deploy root@<ip-сервера>:/opt/energy-effect"
