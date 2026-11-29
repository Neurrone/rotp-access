Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Push-Location $scriptDir
try {
    mdbook build docs_src
    if ($LASTEXITCODE -ne 0) { throw "mdbook build failed with exit code $LASTEXITCODE" }
}
finally {
    Pop-Location
}
