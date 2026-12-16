# Runs every test suite and prints a summary (Windows PowerShell).
# Needs JDK 17+, Maven, Python 3.11+ and Node 20+ on your PATH.  Usage: .\scripts\test-all.ps1   (from the repository root)
$root = Resolve-Path (Join-Path $PSScriptRoot "..")
$failed = @()

function Run-Step($name, $dir, $command) {
    Write-Host "`n=== $name ===" -ForegroundColor Cyan
    Push-Location (Join-Path $root $dir)
    Invoke-Expression $command
    $ok = ($LASTEXITCODE -eq 0)
    Pop-Location
    if ($ok) { Write-Host "PASS: $name" -ForegroundColor Green } else { Write-Host "FAIL: $name" -ForegroundColor Red; $script:failed += $name }
}

foreach ($svc in "user-service", "transaction-service", "fraud-service", "notification-service", "api-gateway") {
    Run-Step "java: $svc" "services\$svc" "mvn -B -q verify"
}
Run-Step "ml-service" "ml-service" "python -m pytest -q"
Run-Step "frontend tests" "frontend" "npm test --silent"
Run-Step "frontend build" "frontend" "npm run build --silent"

Write-Host "`n=============== SUMMARY ===============" -ForegroundColor Cyan
if ($failed.Count -eq 0) { Write-Host "All suites passed." -ForegroundColor Green } else { Write-Host ("FAILED: " + ($failed -join ", ")) -ForegroundColor Red; exit 1 }
