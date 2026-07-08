# Client-side diagnostic + launcher (for PC2).
# Finds out WHY the GUI does not start, then starts it if possible.
# Usage:
#   powershell -ExecutionPolicy Bypass -File check_client.ps1 <server-ip> [port]
# Example:
#   powershell -ExecutionPolicy Bypass -File check_client.ps1 192.168.10.5
# (ASCII only: PowerShell 5.1 misreads UTF-8 .ps1 without BOM)
param(
    [string]$ServerIp = "127.0.0.1",
    [int]$Port = 8080
)
$ErrorActionPreference = 'Continue'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $dir
$fail = $false

Write-Host "================================================="
Write-Host " SpotNavi client check  (server: $ServerIp`:$Port)"
Write-Host "================================================="

# ---- 1. Java runtime ----
Write-Host ""
Write-Host "[1/5] Java runtime"
$javaLine = cmd /c "java -version 2>&1" | Select-Object -First 1
if (-not $javaLine -or $javaLine -match 'not recognized|internal or external') {
    Write-Host "  NG: 'java' command not found."
    Write-Host "      -> Install JDK 17+, or skip all of this and use SpotNavi.exe:"
    Write-Host "         https://github.com/Sphooo-jpn/Dev-software-server/releases/tag/v6.1"
    exit 1
}
Write-Host "  found: $javaLine"
$javaFeature = 0
if ($javaLine -match '"(\d+)(?:\.(\d+))?') {
    if ($matches[1] -eq '1') { $javaFeature = [int]$matches[2] } else { $javaFeature = [int]$matches[1] }
}
Write-Host "  java feature version: $javaFeature"

# ---- 2. Compiled classes present? ----
Write-Host ""
Write-Host "[2/5] Compiled classes"
if (-not (Test-Path "$dir\DemoGui.class")) {
    Write-Host "  NG: DemoGui.class not found in $dir"
    if (Test-Path "$dir\DemoGui.java") {
        Write-Host "      -> compiling now: javac -encoding UTF-8 *.java"
        javac -encoding UTF-8 *.java
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path "$dir\DemoGui.class")) {
            Write-Host "  NG: compile failed. Check the javac errors above."
            exit 1
        }
        Write-Host "  OK: compiled."
    } else {
        Write-Host "      DemoGui.java is also missing -> you are probably on the wrong branch."
        Write-Host "      -> run: git switch v6   (then re-run this script)"
        exit 1
    }
} else {
    Write-Host "  OK: DemoGui.class exists."
}

# ---- 3. Class file version vs runtime version ----
Write-Host ""
Write-Host "[3/5] Version match (most common silent-failure cause)"
$bytes = [System.IO.File]::ReadAllBytes("$dir\DemoGui.class")
$classMajor = $bytes[6] * 256 + $bytes[7]
$needsJava = $classMajor - 44   # 52->Java8, 61->17, 65->21, 68->24
Write-Host "  DemoGui.class needs Java $needsJava or newer (class file version $classMajor)"
if ($javaFeature -gt 0 -and $javaFeature -lt $needsJava) {
    Write-Host "  NG: your 'java' is version $javaFeature but the classes need $needsJava."
    Write-Host "      (This happens when an old JRE sits in PATH before the new JDK.)"
    Write-Host "      Fix A: recompile with YOUR java -> delete *.class, run: javac -encoding UTF-8 *.java"
    Write-Host "             (needs javac 17+; check with: javac -version)"
    Write-Host "      Fix B: run with the full path of a newer java.exe, e.g.:"
    Write-Host "             'C:\Program Files\Java\jdk-21\bin\java.exe' DemoGui $ServerIp $Port"
    Write-Host "      Fix C: use SpotNavi.exe (bundled runtime, nothing to install):"
    Write-Host "             https://github.com/Sphooo-jpn/Dev-software-server/releases/tag/v6.1"
    $fail = $true
} else {
    Write-Host "  OK: runtime is new enough."
}

# ---- 4. Network ----
Write-Host ""
Write-Host "[4/5] Network (can this PC reach the server?)"
$c = New-Object Net.Sockets.TcpClient
try {
    $c.Connect($ServerIp, $Port); $c.Close()
    Write-Host "  OK: $ServerIp`:$Port is reachable."
} catch {
    Write-Host "  NG: cannot reach $ServerIp`:$Port ."
    Write-Host "      -> On the SERVER PC check: is demo_gui.ps1 running? firewall open?"
    Write-Host "      -> Same Wi-Fi? Classroom Wi-Fi may block PC-to-PC (use tethering)."
    Write-Host "      (The GUI will still open, but every action will show a connect error.)"
}

if ($fail) {
    Write-Host ""
    Write-Host "Fix the NG items above, then re-run this script."
    exit 1
}

# ---- 5. Launch, and if it dies instantly, show WHY ----
Write-Host ""
Write-Host "[5/5] Launching GUI ..."
$proc = Start-Process java -ArgumentList "-Dfile.encoding=UTF-8","DemoGui","$ServerIp","$Port" `
    -WorkingDirectory $dir -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput "$dir\gui_launch_out.log" -RedirectStandardError "$dir\gui_launch_err.log"
Start-Sleep -Seconds 5
if ($proc.HasExited) {
    Write-Host "  NG: the GUI process exited immediately. Java said:"
    Write-Host "  ------------------------------------------------"
    Get-Content "$dir\gui_launch_err.log" -ErrorAction SilentlyContinue
    Get-Content "$dir\gui_launch_out.log" -ErrorAction SilentlyContinue
    Write-Host "  ------------------------------------------------"
    Write-Host "  Send this message to the developer if unclear."
    exit 1
}
Write-Host "  OK: GUI is running (check your taskbar for the window)."
