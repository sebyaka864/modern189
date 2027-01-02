# Builds, tests and publishes the version at the top of CHANGELOG.md:
# VERSION, jars, instance zip, both test launches, commit, tag, push. Corvid's next release carries the zip.
# Usage: ./tools/release.ps1 -Version 0.3.0-alpha -Message "Short summary"   (add -DryRun to stop before git)
# -NoLaunch skips the three game launches, for code that already passed them: the game window opens over the desktop.
param(
    [Parameter(Mandatory)] [string] $Version,
    [Parameter(Mandatory)] [string] $Message,
    [switch] $DryRun,
    [switch] $NoLaunch
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$utf8 = New-Object Text.UTF8Encoding $false

$changelog = [IO.File]::ReadAllText((Join-Path $root "CHANGELOG.md"))
if ($changelog -notmatch "(?m)^## $([regex]::Escape($Version))\s*$") { throw "CHANGELOG.md has no '## $Version' section" }
if (git tag --list "v$Version") { throw "tag v$Version exists" }

[IO.File]::WriteAllText((Join-Path $root "VERSION"), $Version, $utf8)
./tools/build.ps1 | Out-Null
./tools/build-shim.ps1 | Out-Null
./tools/build-testmod.ps1 | Out-Null
./tools/build-forge.ps1 | Out-Null
# The modern189 Forge in both launch modes, and the official Forge jar (agent fallback) once.
foreach ($run in @(if (-not $NoLaunch) { @{ flat = $false; official = $false }, @{ flat = $true; official = $false }, @{ flat = $true; official = $true } })) {
    $label = "flat=$($run.flat), official Forge=$($run.official)"
    ./tools/launch.ps1 -Flat:$run.flat -OfficialForge:$run.official -TimeoutSec 150 | Out-Null
    $pass = @(Get-Content run/last-launch.log | Select-String "RESULT .* PASS").Count
    $want = if ($run.official) { 55 } else { 63 }
    if ($pass -ne $want) { throw "tests: $pass/$want PASS ($label)" }
    if (Get-Content run/last-launch.log, run/last-launch.log.err | Select-String "missing hook") { throw "missing hook ($label)" }
    $forge = if ($run.official) { "official build" } else { "modern189 build" }
    if (-not (Get-Content run/last-launch.log | Select-String "Forge: $forge")) { throw "wrong Forge jar ($label)" }
    "tests: $pass/$want PASS ($label)"
}
Remove-Item build/modern189-*-prism.zip -ErrorAction SilentlyContinue
python tools/build_prism.py
$zip = "build/modern189-$Version-prism.zip"
if ($DryRun) { "dry run: $zip ready"; return }

git add -A
$msgFile = Join-Path $env:TEMP "m189msg.txt"
[IO.File]::WriteAllText($msgFile, "${Version}: $Message`n`nCo-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`n", $utf8)
git commit -q -F $msgFile
git tag -a "v$Version" -m "modern189 $Version"
$env:GIT_TERMINAL_PROMPT = "0"
git push -q
git push -q origin "v$Version"
"$zip goes out with the next Corvid release (corvid/tools/release.ps1)"
