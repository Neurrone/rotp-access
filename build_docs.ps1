Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Push-Location $scriptDir
try {
    # mdbook reports progress on stderr; with stderr captured, Windows
    # PowerShell turns that into errors, so only its exit code decides.
    $ErrorActionPreference = "Continue"
    mdbook build docs_src
    $code = $LASTEXITCODE
    $ErrorActionPreference = "Stop"
    if ($code -ne 0) { throw "mdbook build failed with exit code $code" }
}
finally {
    Pop-Location
}
