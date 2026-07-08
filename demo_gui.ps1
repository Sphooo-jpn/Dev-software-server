# One-shot GUI demo: compile -> start server (visible window) -> launch GUI client.
# Usage:
#   powershell -ExecutionPolicy Bypass -File demo_gui.ps1           (server + 1 GUI)
#   powershell -ExecutionPolicy Bypass -File demo_gui.ps1 -Two      (server + 2 GUIs, for A/B demo)
#   powershell -ExecutionPolicy Bypass -File demo_gui.ps1 -Fresh    (reset votes/comments)
#   powershell -ExecutionPolicy Bypass -File demo_gui.ps1 -NoServer (GUI only, server already running)
# (ASCII only: PowerShell 5.1 misreads UTF-8 .ps1 without BOM)
param(
    [switch]$Two,
    [switch]$Fresh,
    [switch]$NoServer
)
$ErrorActionPreference = 'Continue'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $dir
$port = 8080

function Test-Port {
    param([int]$p)
    $c = New-Object Net.Sockets.TcpClient
    try { $c.Connect('127.0.0.1', $p); $c.Close(); return $true } catch { return $false }
}

Write-Host "=== compile ==="
javac -encoding UTF-8 *.java
if ($LASTEXITCODE -ne 0) { Write-Host "COMPILE FAILED"; exit 1 }

if ($Fresh -and (Test-Path "$dir\board-data.json")) {
    Remove-Item "$dir\board-data.json" -Force
    Write-Host "board-data.json removed (fresh start)"
}

if (-not $NoServer) {
    # An OLD server from a previous demo may still hold the port.
    # If so, stop only java processes that are running SpotServer, then start fresh.
    if (Test-Port $port) {
        Write-Host "Port $port is already in use - stopping old SpotServer processes..."
        Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
            Where-Object { $_.CommandLine -match 'SpotServer' } |
            ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
        Start-Sleep -Seconds 1
        if (Test-Port $port) {
            Write-Host "Port $port is still in use by another program. Close it and retry,"
            Write-Host "or start the server on another port manually."
            exit 1
        }
    }
    Write-Host "=== start server (port $port, separate window) ==="
    Start-Process java -ArgumentList "-Dfile.encoding=UTF-8","SpotServer","$port" `
        -WorkingDirectory $dir | Out-Null
    $up = $false
    for ($i = 0; $i -lt 20; $i++) {
        Start-Sleep -Milliseconds 500
        if (Test-Port $port) { $up = $true; break }
    }
    if (-not $up) { Write-Host "SERVER DID NOT START (port $port). Check the server window."; exit 1 }
    Write-Host "Server is up. Do NOT close the server window during the demo."
}

Write-Host "=== launch GUI client ==="
Start-Process javaw -ArgumentList "-Dfile.encoding=UTF-8","DemoGui","127.0.0.1","$port" `
    -WorkingDirectory $dir | Out-Null
if ($Two) {
    Start-Sleep -Seconds 1
    Start-Process javaw -ArgumentList "-Dfile.encoding=UTF-8","DemoGui","127.0.0.1","$port" `
        -WorkingDirectory $dir | Out-Null
    Write-Host "2 GUI windows launched (play user A and user B side by side)."
}

Write-Host ""
Write-Host "GUI is running. Close the GUI window(s) when done."
Write-Host "Server keeps running in its own window (close it or Ctrl+C to stop)."
