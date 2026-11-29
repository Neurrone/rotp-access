# Publish a GitHub release for an existing, pushed tag (v<modVersion>): uploads
# releases\RotpAccess-<tag>.zip with the notes from that version's CHANGELOG.md
# section. Run build_release.ps1 first. Adapted from snd-access's
# create-release.ps1 (docs/reuse-provenance.md); there is no installer asset yet.
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateNotNullOrEmpty()]
    [string]$VersionTag
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Fail([string]$Message) {
    [Console]::Error.WriteLine($Message)
    exit 1
}

function Get-ChangelogSection([string]$ChangelogPath, [string]$ReleaseTitle) {
    $lines = Get-Content -LiteralPath $ChangelogPath
    $heading = "## $ReleaseTitle"
    $startIndex = -1
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i].Trim() -eq $heading) { $startIndex = $i; break }
    }
    if ($startIndex -lt 0) { Fail "Could not find changelog section '$heading' in $ChangelogPath." }
    $endIndex = $lines.Count
    for ($i = $startIndex + 1; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match '^##\s+') { $endIndex = $i; break }
    }
    $sectionLines = @()
    if ($endIndex -gt ($startIndex + 1)) { $sectionLines = $lines[($startIndex + 1)..($endIndex - 1)] }
    $section = ($sectionLines -join [Environment]::NewLine).Trim()
    if ([string]::IsNullOrWhiteSpace($section)) { Fail "Changelog section '$heading' is empty." }
    return $section
}

if ($VersionTag -notmatch '^v\d+\.\d+\.\d+$') {
    Fail "Version tag must be lowercase 'v' plus a three-part version, for example v1.0.0."
}

$root = $PSScriptRoot
$version = $VersionTag.Substring(1)
$versionLine = (Get-Content (Join-Path $root 'gradle.properties')) | Where-Object { $_ -match '^modVersion=(.+)$' } | Select-Object -First 1
if ($null -eq $versionLine -or ($versionLine -split '=', 2)[1].Trim() -ne $version) {
    Fail "gradle.properties modVersion does not match $VersionTag."
}
$zipPath = Join-Path $root "releases\RotpAccess-$VersionTag.zip"
$changelogPath = Join-Path $root 'CHANGELOG.md'
$releaseTitle = "V$version"

if ($null -eq (Get-Command gh -ErrorAction SilentlyContinue)) { Fail "GitHub CLI executable 'gh' was not found on PATH." }
if (-not (Test-Path -LiteralPath $zipPath -PathType Leaf)) { Fail "Release zip not found: $zipPath (run build_release.ps1)." }

Push-Location $root
try {
    $null = & git rev-parse --verify --quiet "refs/tags/$VersionTag"
    if ($LASTEXITCODE -ne 0) { Fail "Tag '$VersionTag' does not exist in the local repository." }
    $null = & git ls-remote --exit-code --tags origin "refs/tags/$VersionTag"
    if ($LASTEXITCODE -ne 0) { Fail "Tag '$VersionTag' does not exist on remote 'origin' (or there is no origin)." }

    $notes = Get-ChangelogSection $changelogPath $releaseTitle
    # The game release this version is tested with (gradle.properties testedGame).
    $gameLine = (Get-Content (Join-Path $root 'gradle.properties')) | Where-Object { $_ -match '^testedGame=(.+)$' } | Select-Object -First 1
    if ($null -eq $gameLine) { Fail "gradle.properties has no testedGame." }
    $testedGame = ($gameLine -split '=', 2)[1].Trim()
    $notes = $notes.TrimEnd() + "`n`nTested with Remnants of the Precursors $testedGame. Use that game release: see Installation in the documentation (rotp-access-docs in the zip, or https://neurrone.github.io/rotp-access/installation.html).`n"
    $notesFile = Join-Path ([System.IO.Path]::GetTempPath()) "RotpAccess-$VersionTag-release-notes.md"
    # UTF-8 without a byte-order mark: gh would keep a BOM in the release body.
    [System.IO.File]::WriteAllText($notesFile, $notes, (New-Object System.Text.UTF8Encoding $false))
    try {
        # The repo the origin remote points at (gh would otherwise ask which remote to use).
        $repoUrl = (& git remote get-url origin).Trim()
        $repo = $repoUrl -replace '^https://github\.com/', '' -replace '^git@github\.com:', '' -replace '\.git$', ''
        & gh release create $VersionTag $zipPath --repo $repo --title $releaseTitle --notes-file $notesFile
        if ($LASTEXITCODE -ne 0) { Fail "GitHub release creation failed with exit code $LASTEXITCODE." }
    } finally {
        Remove-Item -LiteralPath $notesFile -Force -ErrorAction SilentlyContinue
    }
} finally {
    Pop-Location
}
