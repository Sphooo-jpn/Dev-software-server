# Run all tests in order: unit -> integration -> regression(756) -> acceptance.
# Usage: powershell -ExecutionPolicy Bypass -File run_tests.ps1
# (ASCII only: PowerShell 5.1 misreads UTF-8 .ps1 without BOM)
$ErrorActionPreference = 'Continue'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $dir
$port = 8210
$fail = 0

Write-Host "=== 0. compile ==="
javac -encoding UTF-8 *.java
if ($LASTEXITCODE -ne 0) { Write-Host "COMPILE FAILED"; exit 1 }
Write-Host "OK"

Write-Host "=== 1. unit tests (java UnitTests) ==="
java "-Dfile.encoding=UTF-8" UnitTests
if ($LASTEXITCODE -ne 0) { $fail = 1 }

Write-Host "=== 1b. unit tests 2 (java UnitTests2) ==="
java "-Dfile.encoding=UTF-8" UnitTests2
if ($LASTEXITCODE -ne 0) { $fail = 1 }

# start from a clean board for socket tests
if (Test-Path "$dir\board-data.json") { Remove-Item "$dir\board-data.json" -Force }

Write-Host "=== start server (port $port) ==="
$server = Start-Process java -ArgumentList "-Dfile.encoding=UTF-8","SpotServer","$port" `
    -WorkingDirectory $dir -PassThru -WindowStyle Hidden
Start-Sleep -Seconds 2

try {
    Write-Host "=== 2. integration tests (node tests/integration.js) ==="
    node "$dir\tests\integration.js" $port
    if ($LASTEXITCODE -ne 0) { $fail = 1 }

    Write-Host "=== 2b. integration tests 2 (node tests/integration2.js) ==="
    node "$dir\tests\integration2.js" $port
    if ($LASTEXITCODE -ne 0) { $fail = 1 }

    Write-Host "=== 3. regression tests 756 conditions (node regression/regress.js) ==="
    Set-Location "$dir\regression"
    node regress.js $port
    if ($LASTEXITCODE -ne 0) { $fail = 1 }
    Set-Location $dir

    Write-Host "=== 4. acceptance tests (node tests/acceptance.js) ==="
    node "$dir\tests\acceptance.js" $port
    if ($LASTEXITCODE -ne 0) { $fail = 1 }

    Write-Host "=== 4b. acceptance tests 2 (node tests/acceptance2.js) ==="
    node "$dir\tests\acceptance2.js" $port
    if ($LASTEXITCODE -ne 0) { $fail = 1 }

    Write-Host "=== 5. GUI smoke test (java GuiSmokeTest) ==="
    java "-Dfile.encoding=UTF-8" GuiSmokeTest $port
    if ($LASTEXITCODE -ne 0) { $fail = 1 }
} finally {
    if ($server -and -not $server.HasExited) { Stop-Process -Id $server.Id -Force }
    if (Test-Path "$dir\board-data.json") { Remove-Item "$dir\board-data.json" -Force }
}

if ($fail -eq 0) { Write-Host "==== ALL TESTS PASSED ====" } else { Write-Host "==== TESTS FAILED ====" }
exit $fail
