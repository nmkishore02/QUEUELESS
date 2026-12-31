# Runs the QUEUELESS Postman collection with Newman and writes an HTML report.
# Usage (from the postman folder):   .\run-newman.ps1          add -NoReset to keep existing data
# Needs: the backend running on port 8090, Node.js, and "npm install" done once in this folder.
param([switch]$NoReset)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent

# Read local settings (git-ignored) so no password is typed or stored in the collection.
$props = @{}
Get-Content (Join-Path $root 'backend\application-local.properties') |
    Where-Object { $_ -match '^\s*[^#].*=' } |
    ForEach-Object { $k, $v = $_ -split '=', 2; $props[$k.Trim()] = $v.Trim() }

if (-not $NoReset) {
    $mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
    if (-not (Test-Path $mysql)) { $mysql = 'mysql' }
    $env:MYSQL_PWD = $props['DB_PASSWORD']
    Get-Content (Join-Path $root 'database\reset-test-data.sql') -Raw | & $mysql -u $props['DB_USERNAME'] queueless
    $env:MYSQL_PWD = $null
    if ($LASTEXITCODE -ne 0) { throw 'Database reset failed' }
    Write-Host 'Database reset to the clean test baseline.'
}

New-Item -ItemType Directory -Force (Join-Path $PSScriptRoot 'reports') | Out-Null
Push-Location $PSScriptRoot
try {
    npx newman run QUEUELESS.postman_collection.json `
        -e QUEUELESS.local.postman_environment.json `
        --env-var "adminEmail=$($props['ADMIN_EMAIL'])" `
        --env-var "adminPassword=$($props['ADMIN_PASSWORD'])" `
        -r 'cli,htmlextra,junit' `
        --reporter-htmlextra-export reports/newman-report.html `
        --reporter-htmlextra-title 'QUEUELESS API test report' `
        --reporter-htmlextra-skipSensitiveData `
        --reporter-junit-export reports/newman-junit.xml
    exit $LASTEXITCODE
} finally { Pop-Location }
