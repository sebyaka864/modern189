# Startup benchmark: launches the client N times and measures the wall time until FML has sent
# FMLLoadCompleteEvent (the last step before the main menu), then closes that game instance only.
param([int]$Runs = 3, [string[]]$JvmArgs = @())
$root = Split-Path -Parent $PSScriptRoot
$fmlLog = Join-Path $root "run\game\logs\fml-client-latest.log"
$times = @()
for ($i = 1; $i -le $Runs; $i++) {
  $before = @(Get-Process java -ErrorAction SilentlyContinue | ForEach-Object Id)
  $start = Get-Date
  $sw = [Diagnostics.Stopwatch]::StartNew()
  $job = Start-Job -ScriptBlock { param($r, $a) & (Join-Path $r "tools\launch.ps1") -TimeoutSec 90 -JvmArgs $a } -ArgumentList $root, $JvmArgs
  $done = $false
  while ($sw.Elapsed.TotalSeconds -lt 90 -and -not $done) {
    Start-Sleep -Milliseconds 100
    if ((Test-Path $fmlLog) -and (Get-Item $fmlLog).LastWriteTime -gt $start -and
        (Select-String -Path $fmlLog -Pattern "Sent event FMLLoadCompleteEvent to mod Forge" -SimpleMatch -Quiet)) { $done = $true }
  }
  $t = $sw.Elapsed.TotalSeconds
  # stop only the java process this run started
  Get-Process java -ErrorAction SilentlyContinue | Where-Object { $before -notcontains $_.Id -and $_.StartTime -ge $start } |
    Stop-Process -Force -ErrorAction SilentlyContinue
  Stop-Job $job -ErrorAction SilentlyContinue; Remove-Job $job -Force -ErrorAction SilentlyContinue
  if ($done) { $times += $t; "run ${i}: {0:N2} s" -f $t } else { "run ${i}: did not reach the main menu" }
  Start-Sleep -Seconds 2
}
if ($times.Count) { "median: {0:N2} s" -f (($times | Sort-Object)[[int][Math]::Floor($times.Count / 2)]) }
