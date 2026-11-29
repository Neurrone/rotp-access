# Builds the game's compressed "mini" jar from ../Rotp-Fusion (webp images, ogg
# sounds: the same jar the Windows release ships) and moves it to devgame\rotp.jar,
# then deletes the game's target folder (several GB uncompressed).
# The mod compiles against devgame\rotp.jar and dev runs launch it.
param([string]$GameRepo = (Join-Path $PSScriptRoot '..\..\Rotp-Fusion'))
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$GameRepo = (Resolve-Path $GameRepo).Path
$devgame = Join-Path $root 'devgame'
New-Item -ItemType Directory -Force $devgame | Out-Null

Push-Location $GameRepo
try {
    # The pom runs oggenc and cwebp by bare name; both ship in the repo root.
    $env:PATH = "$GameRepo;$env:PATH"
    & mvn -B -q package -DskipTests "-Dmaven.javadoc.skip=true" "-Ddownload.plugin.skip=true" "-Dlaunch4j.skip=true"
    if ($LASTEXITCODE -ne 0) { throw "game build failed" }
    $mini = Get-ChildItem (Join-Path $GameRepo 'target') -Filter '*-mini.jar' | Select-Object -First 1
    if (-not $mini) { throw "no mini jar in $GameRepo\target" }
    Move-Item -Force $mini.FullName (Join-Path $devgame 'rotp.jar')
    $hash = (git -C $GameRepo rev-parse HEAD)
    Set-Content -Encoding ascii (Join-Path $devgame 'rotp.jar.commit') $hash
} finally {
    Pop-Location
    Remove-Item -Recurse -Force (Join-Path $GameRepo 'target') -ErrorAction SilentlyContinue
}
Write-Host "devgame\rotp.jar built from Rotp-Fusion $hash"
