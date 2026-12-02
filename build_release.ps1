# Build the player release zip, releases\RotpAccess-v<modVersion>.zip (the
# version from gradle.properties). Its root is meant to be extracted straight
# into the game folder:
#   rotp-access-install.cmd, rotp-access-uninstall.cmd   (run deploy.ps1)
#   rotp-access-docs\  the player docs, the mdBook built from docs_src\ by
#                      build_docs.ps1 (open rotp-access-docs\index.html; works offline)
#   (no changelog file here: CHANGELOG.md is a page of the docs)
#   mods\rotp-access\  rotpa-host-all.jar, rotpa-module.jar, prism.dll,
#                      Prism's LICENSES\, deploy.ps1, sounds\
# Adapted from snd-access's build_release.ps1 (docs/reuse-provenance.md).
param(
    [switch]$NoBuild,
    # Passed to gradle as -PgameJar when given (a worktree has no devgame\).
    [string]$GameJar = ''
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$releaseDir = Join-Path $root 'releases'
$stageDir = Join-Path $root 'build\release-stage'

$propsPath = Join-Path $root 'gradle.properties'
$versionLine = (Get-Content $propsPath) | Where-Object { $_ -match '^modVersion=(.+)$' } | Select-Object -First 1
if ($null -eq $versionLine) { throw "Could not read modVersion from $propsPath" }
$version = ($versionLine -split '=', 2)[1].Trim()
if ($version -notmatch '^\d+\.\d+\.\d+$') { throw "modVersion '$version' in $propsPath is not a three-part version" }

# The tested game release: the player docs must name the same one.
$gameLine = (Get-Content $propsPath) | Where-Object { $_ -match '^testedGame=(.+)$' } | Select-Object -First 1
if ($null -eq $gameLine) { throw "Could not read testedGame from $propsPath" }
$testedGame = ($gameLine -split '=', 2)[1].Trim()
$installDoc = Join-Path $root 'docs_src\src\installation.md'
if (-not (Select-String -LiteralPath $installDoc -Pattern ([regex]::Escape("**$testedGame**")) -Quiet)) {
    throw "docs_src\src\installation.md does not name the tested game release **$testedGame** (gradle.properties testedGame)."
}

$changelog = Join-Path $root 'CHANGELOG.md'
if (-not (Select-String -LiteralPath $changelog -Pattern "^## V$([regex]::Escape($version))\s*$" -Quiet)) {
    throw "CHANGELOG.md has no '## V$version' section; add the release notes first."
}

if (-not $NoBuild) {
    $gradleArgs = @('-p', $root, 'build')
    if ($GameJar -ne '') { $gradleArgs += "-PgameJar=$GameJar" }
    $ErrorActionPreference = 'Continue' # gradle writes to stderr
    & gradle @gradleArgs
    $code = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($code -ne 0) { throw "gradle build failed with exit code $code" }
}

# The player docs, rebuilt every time (mdbook on PATH; cheap). build_docs.ps1 throws on failure.
& (Join-Path $root 'build_docs.ps1')
$bookDir = Join-Path $root 'docs_src\book'
if (-not (Test-Path -LiteralPath (Join-Path $bookDir 'index.html'))) { throw "The docs build left no $bookDir\index.html" }

$files = [ordered]@{
    'rotp-access-install.cmd'               = Join-Path $root 'release\rotp-access-install.cmd'
    'rotp-access-uninstall.cmd'             = Join-Path $root 'release\rotp-access-uninstall.cmd'
    'mods\rotp-access\rotpa-host-all.jar'   = Join-Path $root 'host\build\libs\rotpa-host-all.jar'
    'mods\rotp-access\rotpa-module.jar'     = Join-Path $root 'module\build\libs\rotpa-module.jar'
    'mods\rotp-access\prism.dll'            = Join-Path $root 'third_party\prism\prism.dll'
    'mods\rotp-access\deploy.ps1'           = Join-Path $root 'deploy.ps1'
}
foreach ($f in $files.Values) {
    if (-not (Test-Path -LiteralPath $f)) { throw "Required file not found: $f" }
}
# The module jar must carry this version (the greeting speaks it).
Add-Type -AssemblyName System.IO.Compression.FileSystem
$jar = [System.IO.Compression.ZipFile]::OpenRead($files['mods\rotp-access\rotpa-module.jar'])
try {
    $entry = $jar.GetEntry('META-INF/MANIFEST.MF')
    if ($null -eq $entry) { throw 'rotpa-module.jar has no manifest' }
    $reader = New-Object System.IO.StreamReader($entry.Open())
    $manifest = $reader.ReadToEnd()
    $reader.Close()
} finally {
    $jar.Dispose()
}
if ($manifest -notmatch "Implementation-Version:\s*$([regex]::Escape($version))\s") {
    throw "rotpa-module.jar is not stamped $version; rebuild (drop -NoBuild)."
}

if (Test-Path $stageDir) { Remove-Item -LiteralPath $stageDir -Recurse -Force }
New-Item -ItemType Directory -Force (Join-Path $stageDir 'mods\rotp-access') | Out-Null
New-Item -ItemType Directory -Force $releaseDir | Out-Null
foreach ($k in $files.Keys) {
    Copy-Item -LiteralPath $files[$k] -Destination (Join-Path $stageDir $k)
}
# Prism is MPL-2.0 (plus its dependencies' licenses); they ship beside the dll.
Copy-Item -Path (Join-Path $root 'third_party\prism\LICENSES') -Destination (Join-Path $stageDir 'mods\rotp-access\LICENSES') -Recurse
# The mod's copy of the game's menu click (the game's own decodes to silence), with its licence note.
Copy-Item -Path (Join-Path $root 'sounds') -Destination (Join-Path $stageDir 'mods\rotp-access\sounds') -Recurse
Copy-Item -Path $bookDir -Destination (Join-Path $stageDir 'rotp-access-docs') -Recurse

$zipPath = Join-Path $releaseDir "RotpAccess-v$version.zip"
if (Test-Path $zipPath) { Remove-Item -LiteralPath $zipPath -Force }
# Entries named with '/' by hand: Windows PowerShell's Compress-Archive and
# ZipFile.CreateFromDirectory both write '\', which other unzip tools mishandle.
Add-Type -AssemblyName System.IO.Compression
$out = [System.IO.Compression.ZipFile]::Open($zipPath, [System.IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($file in @(Get-ChildItem -LiteralPath $stageDir -Recurse -File)) {
        $name = $file.FullName.Substring($stageDir.Length + 1).Replace('\', '/')
        $null = [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($out, $file.FullName, $name,
            [System.IO.Compression.CompressionLevel]::Optimal)
    }
} finally {
    $out.Dispose()
}
Remove-Item -LiteralPath $stageDir -Recurse -Force

# Check what went in.
$zip = [System.IO.Compression.ZipFile]::OpenRead($zipPath)
try {
    $names = @($zip.Entries | ForEach-Object { $_.FullName.Replace('/', '\') })
} finally {
    $zip.Dispose()
}
foreach ($k in @($files.Keys) + 'rotp-access-docs\index.html') {
    if ($names -notcontains $k) { throw "$zipPath is missing $k" }
}
Write-Host "Release zip: $zipPath ($([math]::Round((Get-Item $zipPath).Length / 1MB, 1)) MB, $($names.Count) entries)"
