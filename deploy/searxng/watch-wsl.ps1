# Keep this dedicated distro alive while its Windows owner is signed in.
# Task Scheduler alone can treat a nonzero wsl.exe exit as a completed action.
$ErrorActionPreference = 'Stop'
$failures = 0
while ($failures -lt 5) {
    $started = [DateTime]::UtcNow
    & "$env:WINDIR\System32\wsl.exe" -d Isles-Search -u searxng --cd / --exec /bin/sleep infinity
    if (([DateTime]::UtcNow - $started).TotalMinutes -ge 2) { $failures = 0 }
    $failures++
    Start-Sleep -Seconds ([Math]::Min(60, 10 * $failures))
}
exit 1
