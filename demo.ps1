# One-shot demo: compile -> start server (visible window) -> run scripted scenario
# -> then interactive client.
# Usage:
#   powershell -ExecutionPolicy Bypass -File demo.ps1                 (full demo)
#   powershell -ExecutionPolicy Bypass -File demo.ps1 -NoInteractive  (scenario only)
#   powershell -ExecutionPolicy Bypass -File demo.ps1 -Fresh          (reset votes/comments)
# (ASCII only: PowerShell 5.1 misreads UTF-8 .ps1 without BOM)
param(
    [switch]$NoInteractive,
    [switch]$Fresh
)
$ErrorActionPreference = 'Continue'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $dir
$port = 8080

# Japanese output: align console and JVM to UTF-8
chcp 65001 | Out-Null
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
[Console]::InputEncoding = [System.Text.Encoding]::UTF8

Write-Host "=== compile ==="
javac -encoding UTF-8 *.java
if ($LASTEXITCODE -ne 0) { Write-Host "COMPILE FAILED"; exit 1 }

if ($Fresh -and (Test-Path "$dir\board-data.json")) {
    Remove-Item "$dir\board-data.json" -Force
    Write-Host "board-data.json removed (fresh start)"
}

function Test-Port {
    param([int]$p)
    $c = New-Object Net.Sockets.TcpClient
    try { $c.Connect('127.0.0.1', $p); $c.Close(); return $true } catch { return $false }
}

# An OLD server from a previous demo may still hold the port - stop it first.
if (Test-Port $port) {
    Write-Host "Port $port is already in use - stopping old SpotServer processes..."
    Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
        Where-Object { $_.CommandLine -match 'SpotServer' } |
        ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
    Start-Sleep -Seconds 1
    if (Test-Port $port) { Write-Host "Port $port is still in use by another program."; exit 1 }
}

Write-Host "=== start server (port $port, separate window) ==="
$server = Start-Process java -ArgumentList "-Dfile.encoding=UTF-8","SpotServer","$port" `
    -WorkingDirectory $dir -PassThru
$up = $false
for ($i = 0; $i -lt 20; $i++) {
    Start-Sleep -Milliseconds 500
    if (Test-Port $port) { $up = $true; break }
}
if (-not $up) { Write-Host "SERVER DID NOT START (port $port)."; exit 1 }

Write-Host "=== run demo scenario 1 (votes and comments shared via server) ==="
java "-Dfile.encoding=UTF-8" DemoScenario 127.0.0.1 $port
if ($LASTEXITCODE -ne 0) { Write-Host "SCENARIO 1 FAILED"; Stop-Process -Id $server.Id -Force; exit 1 }

Write-Host ""
Write-Host "=== run demo scenario 2 (use case: congestion push / going / reviews) ==="
java "-Dfile.encoding=UTF-8" DemoScenario2 127.0.0.1 $port
if ($LASTEXITCODE -ne 0) { Write-Host "SCENARIO 2 FAILED"; Stop-Process -Id $server.Id -Force; exit 1 }

if (-not $NoInteractive) {
    Write-Host ""
    Write-Host "=== interactive client (0 to quit) ==="
    java "-Dfile.encoding=UTF-8" DemoClient 127.0.0.1 $port
}

Write-Host ""
Write-Host "Server is still running in its own window (close it or Ctrl+C to stop)."
