# Install (or, with -Uninstall, remove) ROTP Access in a player's game folder:
# the folder holding the game's launch4j EXE (rotp-Fusion-<date>.exe, from the
# official Windows zip) or its jar.
#
# Install:
#  - copies rotpa-host-all.jar, rotpa-module.jar, prism.dll and Prism's
#    licenses, and the mod's sounds folder into <game>\mods\rotp-access\;
#  - for each rotp*.exe, writes the mod's block into <exe name>.l4j.ini, the
#    file launch4j reads extra JVM options from. An ini the player already had
#    is backed up once as <ini>.rotpa-backup; when there was none, an empty
#    <ini>.rotpa-none marker records that. Re-running replaces the block (it
#    never adds a second one) and keeps every other line;
#  - when the folder holds a rotp*.jar, writes rotp-access.cmd, the launcher
#    for players who run the jar with their own Java.
# Uninstall: restores each ini from its backup (or deletes an ini the mod
# created), removes the mod's files and the launcher. settings.json (the mod's
# settings) stays in mods\rotp-access unless -RemoveSettings is given.
#
# Run from a release (this script sits in mods\rotp-access with the mod's
# files; with no -GameDir the game folder is the one holding that mods folder)
# or from the repo (gradle build first unless -NoBuild). The install copies
# this script into <game>\mods\rotp-access too, so the uninstall is always there.
#
# launch4j facts this relies on (verified on the 2026-11-28 release, launch4j
# 3.14): it expands %EXEDIR% in the ini; an option whose path has a space must
# be quoted on its line; a UTF-8 BOM corrupts the first option and the game
# then exits without a word, so the ini is always written without one.
param(
    [string]$GameDir = '',
    [switch]$Uninstall,
    [switch]$RemoveSettings,
    [switch]$NoBuild,
    # Extra JVM options written into the block (testing: '-Drotpa.dev=1').
    [string[]]$JvmOption = @()
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$modName = 'rotp-access'
$blockBegin = '# rotp-access begin: written by ROTP Access deploy.ps1; uninstall removes it'
$blockEnd = '# rotp-access end'
$launcherName = 'rotp-access.cmd'
$launcherTag = 'rem ROTP Access launcher'
$modFiles = @('rotpa-host-all.jar', 'rotpa-module.jar', 'prism.dll', 'deploy.ps1')
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

# A plain message and exit code 1 (a screen reader then reads one line, not a
# PowerShell error record). Unexpected errors still stop with their record.
function Fail([string]$message) {
    [Console]::Error.WriteLine("ROTP Access: $message")
    exit 1
}

function Write-TextNoBom([string]$path, [string[]]$lines) {
    $text = ($lines -join "`r`n") + "`r`n"
    [System.IO.File]::WriteAllText($path, $text, $utf8NoBom)
}

# The ini's lines, with any BOM dropped.
function Read-Lines([string]$path) {
    $text = [System.IO.File]::ReadAllText($path, $utf8NoBom)
    if ($text.Length -gt 0 -and $text[0] -eq [char]0xFEFF) { $text = $text.Substring(1) }
    $lines = @($text -split "`r?`n")
    # Drop the trailing empty lines (the final newline among them).
    $n = $lines.Count
    while ($n -gt 0 -and $lines[$n - 1].Trim() -eq '') { $n-- }
    if ($n -eq 0) { return , @() }
    return , @($lines[0..($n - 1)])
}

# The lines outside the mod's block. Fails on a begin without an end.
function Remove-Block([string[]]$lines, [string]$path) {
    $kept = New-Object System.Collections.Generic.List[string]
    $inside = $false
    foreach ($line in $lines) {
        if ($line.Trim() -eq $blockBegin) {
            if ($inside) { Fail "$path has two block starts without an end; fix it by hand or restore its .rotpa-backup." }
            $inside = $true
            continue
        }
        if ($line.Trim() -eq $blockEnd) {
            if (-not $inside) { Fail "$path has a block end without a start; fix it by hand or restore its .rotpa-backup." }
            $inside = $false
            continue
        }
        if (-not $inside) { $kept.Add($line) }
    }
    if ($inside) { Fail "$path has a block start without an end; fix it by hand or restore its .rotpa-backup." }
    return , $kept.ToArray()
}

function Has-Block([string[]]$lines) {
    foreach ($line in $lines) { if ($line.Trim() -eq $blockBegin) { return $true } }
    return $false
}

function Same-Lines([string[]]$a, [string[]]$b) {
    if ($a.Count -ne $b.Count) { return $false }
    for ($i = 0; $i -lt $a.Count; $i++) { if ($a[$i] -cne $b[$i]) { return $false } }
    return $true
}

# --- the game folder ---
$inRelease = Test-Path -LiteralPath (Join-Path $PSScriptRoot 'rotpa-host-all.jar')
if ($GameDir -eq '') {
    $GameDir = $PSScriptRoot
    if ((Split-Path $PSScriptRoot -Leaf) -eq $modName -and (Split-Path (Split-Path $PSScriptRoot -Parent) -Leaf) -eq 'mods') {
        $GameDir = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
    }
    if (-not (Get-ChildItem -LiteralPath $GameDir -File | Where-Object { $_.Name -like 'rotp*.exe' -or $_.Name -like 'rotp*.jar' })) {
        Fail "no game in $GameDir. Extract the mod's zip into the folder that holds the game's rotp EXE or jar and run rotp-access-install.cmd there, or give that folder: rotp-access-install.cmd `"<game folder>`" (or deploy.ps1 -GameDir <game folder>)."
    }
}
if (-not (Test-Path -LiteralPath $GameDir -PathType Container)) { Fail "game folder not found: $GameDir" }
$GameDir = (Resolve-Path -LiteralPath $GameDir).Path.TrimEnd('\')
$exes = @(Get-ChildItem -LiteralPath $GameDir -File -Filter '*.exe' | Where-Object { $_.Name -like 'rotp*.exe' })
$jars = @(Get-ChildItem -LiteralPath $GameDir -File -Filter '*.jar' | Where-Object { $_.Name -like 'rotp*.jar' })
$modDir = Join-Path $GameDir "mods\$modName"
$launcherPath = Join-Path $GameDir $launcherName

# Files in use cannot be replaced: refuse while the game runs from this folder.
$running = @(Get-Process | Where-Object {
        try { $_.Path -and $_.Path.StartsWith($GameDir + '\', [System.StringComparison]::OrdinalIgnoreCase) } catch { $false }
    })
if ($running.Count -gt 0) {
    Fail "the game is running from $GameDir ($(($running | ForEach-Object { $_.Name }) -join ', ')). Close it and run this again."
}

if ($Uninstall) {
    $changed = New-Object System.Collections.Generic.List[string]
    $inis = @(Get-ChildItem -LiteralPath $GameDir -File -Filter '*.l4j.ini')
    foreach ($ini in $inis) {
        $path = $ini.FullName
        $backup = "$path.rotpa-backup"
        $none = "$path.rotpa-none"
        $lines = Read-Lines $path
        $hasBackup = Test-Path -LiteralPath $backup
        $hasNone = Test-Path -LiteralPath $none
        if (-not (Has-Block $lines) -and -not $hasBackup -and -not $hasNone) { continue }
        $stripped = Remove-Block $lines $path
        if ($hasBackup) {
            if (Same-Lines $stripped (Read-Lines $backup)) {
                Copy-Item -LiteralPath $backup -Destination $path -Force
                Remove-Item -LiteralPath $backup -Force
                $changed.Add("restored $path from its backup")
            } else {
                # The player changed the ini since the install: keep those
                # changes, take out only the mod's block, keep the backup.
                Write-TextNoBom $path $stripped
                $changed.Add("removed the mod's lines from $path; it differs from $backup (kept) beyond them")
            }
        } elseif ($hasNone -and $stripped.Count -eq 0) {
            Remove-Item -LiteralPath $path -Force
            $changed.Add("deleted $path (the mod had created it)")
        } else {
            Write-TextNoBom $path $stripped
            $changed.Add("removed the mod's lines from $path")
        }
        if ($hasNone) { Remove-Item -LiteralPath $none -Force }
    }
    # Markers whose ini is gone.
    foreach ($m in @(Get-ChildItem -LiteralPath $GameDir -File -Filter '*.l4j.ini.rotpa-none')) {
        Remove-Item -LiteralPath $m.FullName -Force
    }
    if (Test-Path -LiteralPath $launcherPath) {
        if ((Get-Content -LiteralPath $launcherPath -TotalCount 3) -contains $launcherTag) {
            Remove-Item -LiteralPath $launcherPath -Force
            $changed.Add("deleted $launcherPath")
        } else {
            Write-Warning "$launcherPath is not the mod's launcher; left in place."
        }
    }
    if (Test-Path -LiteralPath $modDir) {
        foreach ($f in $modFiles) {
            $p = Join-Path $modDir $f
            if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Force }
        }
        foreach ($d in @('LICENSES', 'sounds')) {
            $p = Join-Path $modDir $d
            if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force }
        }
        if ($RemoveSettings) {
            foreach ($f in @('settings.json', 'settings.broken.json')) {
                $p = Join-Path $modDir $f
                if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Force }
            }
        }
        if (@(Get-ChildItem -LiteralPath $modDir -Force).Count -eq 0) {
            Remove-Item -LiteralPath $modDir -Force
            $mods = Split-Path $modDir -Parent
            if (@(Get-ChildItem -LiteralPath $mods -Force).Count -eq 0) { Remove-Item -LiteralPath $mods -Force }
            $changed.Add("deleted $modDir")
        } else {
            $changed.Add("removed the mod's files from $modDir; kept: $((Get-ChildItem -LiteralPath $modDir -Name) -join ', ')")
        }
    }
    if ($changed.Count -eq 0) {
        Write-Host "ROTP Access is not installed in $GameDir; nothing to do."
    } else {
        $changed | ForEach-Object { Write-Host $_ }
        Write-Host 'ROTP Access uninstalled. The game starts without the mod.'
        Write-Host 'If you extracted the release here, its rotp-access-install.cmd, rotp-access-uninstall.cmd and its rotp-access-docs folder can be deleted.'
    }
    exit 0
}

# --- install ---
if ($exes.Count -eq 0 -and $jars.Count -eq 0) {
    Fail "no rotp*.exe or rotp*.jar in $GameDir. Point -GameDir at the folder you start the game from."
}

if ($inRelease) {
    $src = @{}
    foreach ($f in $modFiles) { $src[$f] = Join-Path $PSScriptRoot $f }
    $licSrc = Join-Path $PSScriptRoot 'LICENSES'
    $soundsSrc = Join-Path $PSScriptRoot 'sounds'
} else {
    if (-not (Test-Path -LiteralPath (Join-Path $PSScriptRoot 'settings.gradle'))) {
        Fail "neither a release (the mod's jars next to this script) nor the mod's source tree: $PSScriptRoot"
    }
    if (-not $NoBuild) {
        $ErrorActionPreference = 'Continue' # gradle writes to stderr
        & gradle -p $PSScriptRoot build
        $code = $LASTEXITCODE
        $ErrorActionPreference = 'Stop'
        if ($code -ne 0) { Fail "gradle build failed (exit $code)" }
    }
    $src = @{
        'rotpa-host-all.jar' = Join-Path $PSScriptRoot 'host\build\libs\rotpa-host-all.jar'
        'rotpa-module.jar'   = Join-Path $PSScriptRoot 'module\build\libs\rotpa-module.jar'
        'prism.dll'          = Join-Path $PSScriptRoot 'third_party\prism\prism.dll'
        'deploy.ps1'         = Join-Path $PSScriptRoot 'deploy.ps1'
    }
    $licSrc = Join-Path $PSScriptRoot 'third_party\prism\LICENSES'
    $soundsSrc = Join-Path $PSScriptRoot 'sounds'
}
if (-not (Test-Path -LiteralPath $soundsSrc)) { Fail "missing the mod's sounds folder: $soundsSrc" }
foreach ($f in $modFiles) {
    if (-not (Test-Path -LiteralPath $src[$f])) { Fail "missing mod file: $($src[$f])" }
}

New-Item -ItemType Directory -Force $modDir | Out-Null
$sameDir = (Resolve-Path -LiteralPath (Split-Path $src['prism.dll'] -Parent)).Path.TrimEnd('\') -ieq $modDir
if (-not $sameDir) {
    foreach ($f in $modFiles) { Copy-Item -LiteralPath $src[$f] -Destination (Join-Path $modDir $f) -Force }
    if (Test-Path -LiteralPath $licSrc) {
        $licDst = Join-Path $modDir 'LICENSES'
        if (Test-Path -LiteralPath $licDst) { Remove-Item -LiteralPath $licDst -Recurse -Force }
        Copy-Item -LiteralPath $licSrc -Destination $licDst -Recurse
    }
    # The mod's own copies of game sounds the game cannot play (its menu click).
    $soundsDst = Join-Path $modDir 'sounds'
    if (Test-Path -LiteralPath $soundsDst) { Remove-Item -LiteralPath $soundsDst -Recurse -Force }
    Copy-Item -LiteralPath $soundsSrc -Destination $soundsDst -Recurse
}
Write-Host "Mod files in $modDir"

foreach ($opt in $JvmOption) {
    if (-not $opt.StartsWith('-')) { Fail "a JVM option must start with '-': $opt" }
}
# %EXEDIR% is launch4j's: the EXE's folder, so the install survives moving the folder.
$block = @($blockBegin,
    "`"-javaagent:%EXEDIR%\mods\$modName\rotpa-host-all.jar`"",
    "`"-Drotpa.module=%EXEDIR%\mods\$modName\rotpa-module.jar`"",
    "`"-Djna.library.path=%EXEDIR%\mods\$modName`"") + @($JvmOption | ForEach-Object { "`"$_`"" }) + @($blockEnd)

foreach ($exe in $exes) {
    $ini = Join-Path $GameDir ($exe.BaseName + '.l4j.ini')
    $backup = "$ini.rotpa-backup"
    $none = "$ini.rotpa-none"
    $kept = @()
    if (Test-Path -LiteralPath $ini) {
        $lines = Read-Lines $ini
        $kept = Remove-Block $lines $ini
        if (-not (Test-Path -LiteralPath $backup) -and -not (Test-Path -LiteralPath $none)) {
            if (Has-Block $lines) {
                # Patched before, backup since lost: back up what is the player's.
                Write-TextNoBom $backup $kept
            } else {
                Copy-Item -LiteralPath $ini -Destination $backup
            }
            Write-Host "Backed up $ini as $backup"
        }
    } elseif (-not (Test-Path -LiteralPath $none)) {
        [System.IO.File]::WriteAllText($none, '', $utf8NoBom)
    }
    Write-TextNoBom $ini (@($kept) + $block)
    if (-not (Has-Block (Read-Lines $ini))) { Fail "writing $ini did not take" }
    Write-Host "Patched $ini (the EXE $($exe.Name) now loads the mod)"
}

if ($jars.Count -gt 0) {
    $launcher = @(
        '@echo off',
        $launcherTag,
        'rem for players who run the game jar with their own Java 17 or newer. Written by deploy.ps1; uninstall removes it.',
        'rem The game needs a program argument: with none it restarts itself with more memory and loses the mod.',
        'setlocal',
        'cd /d "%~dp0"',
        'set "JAR="',
        'for /f "delims=" %%J in (''dir /b /a-d /o-d "rotp*.jar" 2^>nul'') do if not defined JAR set "JAR=%%J"',
        'if not defined JAR (',
        '    echo ROTP Access: no rotp jar in %~dp0',
        '    pause',
        '    exit /b 1',
        ')',
        'where java >nul 2>nul',
        'if errorlevel 1 (',
        '    echo ROTP Access: Java was not found. Install Java 17 or newer, or use the game EXE.',
        '    pause',
        '    exit /b 1',
        ')',
        'set "ARGS=%*"',
        'if "%~1"=="" set "ARGS=arg1"',
        'echo Starting %JAR% with ROTP Access',
        "java -Xmx3500m `"-javaagent:%~dp0mods\$modName\rotpa-host-all.jar`" `"-Drotpa.module=%~dp0mods\$modName\rotpa-module.jar`" `"-Djna.library.path=%~dp0mods\$modName`" -jar `"%JAR%`" %ARGS%",
        'if errorlevel 1 (',
        '    echo The game ended with error code %errorlevel%.',
        '    pause',
        ')'
    )
    if ((Test-Path -LiteralPath $launcherPath) -and -not ((Get-Content -LiteralPath $launcherPath -TotalCount 3) -contains $launcherTag)) {
        Fail "$launcherPath exists and is not the mod's launcher; move it away and run this again."
    }
    [System.IO.File]::WriteAllText($launcherPath, (($launcher -join "`r`n") + "`r`n"), [System.Text.Encoding]::ASCII)
    Write-Host "Wrote $launcherPath (starts $(($jars | ForEach-Object { $_.Name }) -join ' or ') with the mod)"
}
if ($exes.Count -eq 0) {
    Write-Host 'No game EXE here: start the game with rotp-access.cmd.'
}
Write-Host "ROTP Access is installed in $GameDir. To uninstall, run rotp-access-uninstall.cmd, or: powershell -ExecutionPolicy Bypass -File `"$modDir\deploy.ps1`" -Uninstall"
