# Stops the dev game (and a deployed game run with the mod) without touching
# any other Java process: the Gradle daemon keeps running, so the next build
# stays fast and starts no new daemon. The game is the java/javaw process
# whose command line loads the mod's agent or the game's main class.
$game = Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" |
    Where-Object { $_.CommandLine -match 'rotpa-host-all\.jar|rotp\.Rotp(Governor)?\b' }
if (-not $game) {
    Write-Output 'no game running'
    exit 0
}
foreach ($p in $game) {
    Stop-Process -Id $p.ProcessId -Force -ErrorAction SilentlyContinue
    Write-Output "stopped game process $($p.ProcessId)"
}
