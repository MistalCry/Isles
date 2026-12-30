$ErrorActionPreference='Stop'
$name='Isles-Search-WSL'
$me=[System.Security.Principal.WindowsIdentity]::GetCurrent().Name
$watcher=(Resolve-Path -LiteralPath (Join-Path $PSScriptRoot 'watch-wsl.ps1')).Path
$act=New-ScheduledTaskAction -Execute "$env:WINDIR\System32\WindowsPowerShell\v1.0\powershell.exe" -Argument ('-NoProfile -NonInteractive -WindowStyle Hidden -File "' + $watcher + '"')
$trigger=New-ScheduledTaskTrigger -AtLogOn -User $me
$principal=New-ScheduledTaskPrincipal -UserId $me -LogonType Interactive -RunLevel Limited
$settings=New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero) -MultipleInstances IgnoreNew -RestartCount 5 -RestartInterval (New-TimeSpan -Minutes 1)
$existing=Get-ScheduledTask -TaskName $name -ErrorAction SilentlyContinue
if (!$existing) {
    Register-ScheduledTask -TaskName $name -Action $act -Trigger $trigger -Principal $principal -Settings $settings | Out-Null
} else {
    $oldAction=$existing.Actions.Execute -eq "$env:WINDIR\System32\wsl.exe" -and $existing.Actions.Arguments -eq '-d Isles-Search -u searxng --cd / --exec /bin/sleep infinity'
    $sameAction=$existing.Actions.Execute -eq $act.Execute -and $existing.Actions.Arguments -eq $act.Arguments
    if ($existing.Actions.Count -ne 1 -or !($oldAction -or $sameAction)) {throw 'Unexpected task, no settings changed'}
    if ($oldAction -and $existing.State -eq 'Running') {
        Stop-ScheduledTask -TaskName $name
        Start-Sleep -Seconds 2
    }
    Set-ScheduledTask -TaskName $name -Action $act -Settings $settings -Principal $principal | Out-Null
}
if ((Get-ScheduledTask -TaskName $name).State -ne 'Running') { Start-ScheduledTask -TaskName $name }
for ($attempt=0; $attempt -lt 30; $attempt++) {
    try {
        $page=Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:8888/' -TimeoutSec 2
        if ($page.StatusCode -eq 200 -and $page.Content -match 'SearXNG') { break }
    } catch { }
    Start-Sleep -Seconds 1
}
if ($attempt -ge 30) { throw 'SearXNG did not become ready on 127.0.0.1:8888' }
Get-ScheduledTask -TaskName $name | Select-Object TaskName,State
