# Dev launch: build the mod, then run ROTP Fusion from devgame\ (its own jar,
# Remnants.cfg and saves; the player's install is never touched) with the agent,
# the dev server and the hot-reloadable module. Speech is muted unless -Speak.
param(
    [switch]$NoBuild,
    [switch]$Speak,
    [int]$Port = 8771,
    [string]$Save = ''
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$devgame = Join-Path $root 'devgame'
$gameJar = Join-Path $devgame 'rotp.jar'
if (-not (Test-Path $gameJar)) {
    & (Join-Path $root 'tools\build-game.ps1')
}
if (-not $NoBuild) {
    & gradle -p $root build
    if ($LASTEXITCODE -ne 0) { throw "gradle build failed" }
}

$hostJar   = Join-Path $root 'host\build\libs\rotpa-host-all.jar'
$replJar   = Join-Path $root 'devrepl\build\libs\rotpa-devrepl.jar'
$moduleJar = Join-Path $root 'module\build\libs\rotpa-module.jar'
$prismDir  = Join-Path $root 'third_party\prism'
foreach ($f in @($hostJar, $replJar, $moduleJar)) {
    if (-not (Test-Path $f)) { throw "missing artifact: $f" }
}
if ($Speak) { Remove-Item Env:ROTPA_NO_SPEECH -ErrorAction SilentlyContinue } else { $env:ROTPA_NO_SPEECH = '1' }

# The first program argument must be present: with none, the game relaunches
# itself with more memory and the agent would be lost (Rotp.java:112). A path
# ending .rotp loads that save.
$arg = if ($Save) { $Save } else { 'arg1' }
# The mod and the game log to stderr; Windows PowerShell would treat that as
# a terminating error under 'Stop'.
$ErrorActionPreference = 'Continue'
Push-Location $devgame
try {
    java "-javaagent:$hostJar" -Xmx3g `
        "-Drotpa.dev=1" "-Drotpa.dev.port=$Port" `
        "-Drotpa.module=$moduleJar" `
        "-Djna.library.path=$prismDir" `
        "-Drotpa.sounds=$(Join-Path $root 'sounds')" `
        -cp "rotp.jar;$replJar" `
        rotp.Rotp $arg
} finally {
    Pop-Location
}
