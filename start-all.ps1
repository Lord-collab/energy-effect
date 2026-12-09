# ============================================================================
# start-all.ps1 — запуск базы данных и сервера API проекта «ЭнергоЭффект»
#
# Зачем: и MariaDB, и сервер должны работать ДО и ВО ВРЕМЯ защиты.
#
# Ключевой момент — процессы запускаются С РАЗРЫВОМ ОТ ОКНА КОНСОЛИ
# (CREATE_BREAKAWAY_FROM_JOB + DETACHED_PROCESS). Обычный Start-Process
# создаёт дочерний процесс, который умирает вместе с окном терминала:
# закрыли вкладку — упал сервер, и приложение на телефоне показало
# «нет связи с сервером». С разрывом процесс переживает закрытие окна.
#
# Использование:
#   pwsh -File .\start-all.ps1            # поднять всё, что не работает
#   pwsh -File .\start-all.ps1 -Watch     # + следить и перезапускать
# ============================================================================

[CmdletBinding()]
param(
    [switch]$Watch,
    [switch]$WatchDetached,
    [int]$CheckSeconds = 10,
    [string]$MysqlDir = "C:\Users\Lenovo\AppData\Local\PowerToys\Tools\mariadb-11.4.7-winx64",
    [string]$ProjectDir = $PSScriptRoot,
    [int]$Port = 8081,
    [string]$DbName = "energy_effect_practice"
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

# Копия для практики: своя база и порт, чтобы не мешать основному проекту.
$env:DB_NAME = $DbName
$env:SERVER_PORT = $Port
if (-not $env:CORS_HOSTS) { $env:CORS_HOSTS = "localhost:$Port,127.0.0.1:$Port" }

# Настройки помощника (LLM_*) можно держать в deploy\.env — он в .gitignore.
# Уже заданные переменные окружения имеют приоритет.
$llmEnv = Join-Path $PSScriptRoot "deploy\.env"
if (Test-Path $llmEnv) {
    Get-Content $llmEnv | Where-Object { $_ -match '^LLM_[A-Z_]+=' } | ForEach-Object {
        $name, $value = $_ -split '=', 2
        if (-not (Test-Path "Env:$name")) { Set-Item -Path "Env:$name" -Value $value.Trim() }
    }
}

$javaExe = "C:\Program Files\Android\openjdk\jdk-21.0.8\bin\java.exe"
$libDir  = Join-Path $ProjectDir "server\build\install\server\lib"

# ---------------------------------------------------------------------------
# Запуск процесса, отсоединённого от окна консоли
# ---------------------------------------------------------------------------
if (-not ("Detach" -as [type])) {
    Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;

public static class Detach
{
    [StructLayout(LayoutKind.Sequential)]
    public struct STARTUPINFO
    {
        public int cb; public string lpReserved; public string lpDesktop; public string lpTitle;
        public int dwX; public int dwY; public int dwXSize; public int dwYSize;
        public int dwXCountChars; public int dwYCountChars; public int dwFillAttribute;
        public int dwFlags; public short wShowWindow; public short cbReserved2;
        public IntPtr lpReserved2; public IntPtr hStdInput; public IntPtr hStdOutput; public IntPtr hStdError;
    }

    [StructLayout(LayoutKind.Sequential)]
    public struct PROCESS_INFORMATION
    {
        public IntPtr hProcess; public IntPtr hThread; public int dwProcessId; public int dwThreadId;
    }

    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    static extern bool CreateProcess(
        string lpApplicationName, string lpCommandLine,
        IntPtr lpProcessAttributes, IntPtr lpThreadAttributes,
        bool bInheritHandles, uint dwCreationFlags,
        IntPtr lpEnvironment, string lpCurrentDirectory,
        ref STARTUPINFO lpStartupInfo, out PROCESS_INFORMATION lpProcessInformation);

    [DllImport("kernel32.dll", SetLastError = true)]
    static extern bool CloseHandle(IntPtr hObject);

    const uint CREATE_BREAKAWAY_FROM_JOB = 0x01000000;
    const uint DETACHED_PROCESS          = 0x00000008;
    const uint CREATE_NEW_PROCESS_GROUP  = 0x00000200;
    const uint CREATE_NO_WINDOW          = 0x08000000;

    /// <summary>Запускает процесс, отвязанный от вызывающей оболочки.</summary>
    public static int Start(string commandLine, string workingDirectory, bool noWindow)
    {
        STARTUPINFO si = new STARTUPINFO();
        si.cb = Marshal.SizeOf(si);
        PROCESS_INFORMATION pi;

        uint flags = CREATE_BREAKAWAY_FROM_JOB | DETACHED_PROCESS | CREATE_NEW_PROCESS_GROUP;
        if (noWindow) flags |= CREATE_NO_WINDOW;

        if (!CreateProcess(null, commandLine, IntPtr.Zero, IntPtr.Zero, false, flags,
                           IntPtr.Zero, workingDirectory, ref si, out pi))
        {
            throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
        }
        CloseHandle(pi.hThread);
        CloseHandle(pi.hProcess);
        return pi.dwProcessId;
    }
}
"@
}

function Start-Disconnected([string]$commandLine, [string]$workDir, [bool]$noWindow = $true) {
    # Сначала пробуем разрыв от job-объекта; если система запрещает —
    # откатываемся на WMI, он тоже переживает закрытие окна.
    try {
        return [Detach]::Start($commandLine, $workDir, $noWindow)
    } catch {
        Write-Host ("  (разрыв от окна недоступен: {0}) — запускаю через WMI" -f $_.Exception.Message) -ForegroundColor DarkGray
        $r = Invoke-CimMethod -ClassName Win32_Process -MethodName Create `
            -Arguments @{ CommandLine = $commandLine; CurrentDirectory = $workDir }
        return $r.ProcessId
    }
}

function Test-Port([int]$p) {
    try {
        $c = New-Object Net.Sockets.TcpClient
        $r = $c.BeginConnect("127.0.0.1", $p, $null, $null)
        $ok = $r.AsyncWaitHandle.WaitOne(2000)
        if ($ok) { $c.EndConnect($r) }
        $c.Close()
        return $ok
    } catch { return $false }
}

# ---------------------------------------------------------------- MariaDB
function Start-MariaDb {
    $exe = Join-Path $MysqlDir "bin\mysqld.exe"
    $ini = Join-Path $MysqlDir "my.ini"
    Write-Host "Поднимаю MariaDB…" -ForegroundColor Cyan
    $pid1 = Start-Disconnected "`"$exe`" --defaults-file=`"$ini`"" $MysqlDir
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Port 3306) {
            Write-Host ("MariaDB готова (PID {0})." -f $pid1) -ForegroundColor Green
            return $true
        }
    }
    Write-Host "MariaDB не поднялась за 30 секунд." -ForegroundColor Red
    return $false
}

# ---------------------------------------------------------------- Сервер
function Start-ApiServer {
    if (-not (Test-Path $libDir)) {
        Write-Host "Сервер не собран. Выполните: .\gradlew.bat :server:installDist" -ForegroundColor Yellow
        return $false
    }
    Write-Host "Поднимаю сервер API…" -ForegroundColor Cyan
    # Журнал пишет сам сервер (logback, файловый приложитель) — оболочка
    # с перенаправлением вывода не нужна и при запуске без окна не работает.
    $logDir = Join-Path $ProjectDir "logs"
    if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Force -Path $logDir | Out-Null }
    $cmd = "`"$javaExe`" -Dfile.encoding=UTF-8 -Denergy.log.dir=`"$logDir`" -cp `"$libDir\*`" com.energyeffect.server.ApplicationKt"
    $pid1 = Start-Disconnected $cmd $ProjectDir
    for ($i = 0; $i -lt 40; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Port $Port) {
            Write-Host ("Сервер готов (PID {0}), порт {1}." -f $pid1, $Port) -ForegroundColor Green
            return $true
        }
    }
    Write-Host "Сервер не поднялся за 40 секунд." -ForegroundColor Red
    return $false
}

if (-not (Test-Port 3306)) { Start-MariaDb | Out-Null }
if (-not (Test-Port $Port)) { Start-ApiServer | Out-Null }

Write-Host ""
Write-Host ("MariaDB : порт 3306 — " + $(if (Test-Port 3306) { "работает" } else { "НЕ РАБОТАЕТ" })) -ForegroundColor $(if (Test-Port 3306) { "Green" } else { "Red" })
Write-Host ("Сервер  : порт $Port — " + $(if (Test-Port $Port) { "работает" } else { "НЕ РАБОТАЕТ" })) -ForegroundColor $(if (Test-Port $Port) { "Green" } else { "Red" })
try {
    $health = Invoke-RestMethod -Uri "http://127.0.0.1:$Port/health" -TimeoutSec 5
    Write-Host ("Проверка : " + ($health | ConvertTo-Json -Compress)) -ForegroundColor Green
} catch {
    Write-Host "Проверка : сервер не отвечает" -ForegroundColor Red
}

if ($WatchDetached) {
    # Наблюдателя запускаем через Start-Process: у него своя консоль,
    # поэтому он переживает закрытие окна, из которого его запустили.
    # (Detach::Start для pwsh не годится — MSIX-сборка с DETACHED_PROCESS
    # сразу завершается.)
    $watchExe = (Get-Process -Id $PID).Path
    $watch = Start-Process -FilePath $watchExe -WindowStyle Hidden -PassThru `
        -ArgumentList '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$PSCommandPath`"", `
                      '-Watch', '-ProjectDir', "`"$ProjectDir`"", '-MysqlDir', "`"$MysqlDir`""
    Write-Host ""
    Write-Host ("Наблюдатель запущен (PID {0}) — переживёт закрытие этого окна." -f $watch.Id) -ForegroundColor Cyan
    exit 0
}

if (-not $Watch) {
    Write-Host ""
    Write-Host "Готово. Процессы отвязаны от этого окна — закрывайте его, они продолжат работать." -ForegroundColor Cyan
    exit 0
}

# --- Режим наблюдателя ---
Write-Host ""
Write-Host "Режим наблюдателя: слежу за MariaDB и сервером (Ctrl+C для выхода)." -ForegroundColor Cyan
while ($true) {
    if (-not (Test-Port 3306)) {
        Write-Host ("[{0}] MariaDB не отвечает — перезапускаю…" -f (Get-Date -Format "HH:mm:ss")) -ForegroundColor Yellow
        Start-MariaDb | Out-Null
    }
    if (-not (Test-Port $Port)) {
        Write-Host ("[{0}] Сервер не отвечает — перезапускаю…" -f (Get-Date -Format "HH:mm:ss")) -ForegroundColor Yellow
        Start-ApiServer | Out-Null
    }
    Start-Sleep -Seconds $CheckSeconds
}
