# Builds, tests and publishes the version at the top of CHANGELOG.md:
# VERSION, update.json, jars, Prism zip, both test launches, commit, tag, push, GitHub prerelease.
# Usage: ./tools/release.ps1 -Version 0.3.0-alpha -Message "Short summary"   (add -DryRun to stop before git)
# -Stable publishes a normal release instead of a prerelease.
# -NoLaunch skips the three game launches, for code that already passed them: the game window opens over the desktop.
param(
    [Parameter(Mandatory)] [string] $Version,
    [Parameter(Mandatory)] [string] $Message,
    [switch] $DryRun,
    [switch] $NoLaunch,
    [switch] $Stable
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$utf8 = New-Object Text.UTF8Encoding $false
$gh = "C:\Program Files\GitHub CLI\gh.exe"

$changelog = [IO.File]::ReadAllText((Join-Path $root "CHANGELOG.md"))
if ($changelog -notmatch "(?m)^## $([regex]::Escape($Version))\s*$") { throw "CHANGELOG.md has no '## $Version' section" }
if (git tag --list "v$Version") { throw "tag v$Version exists" }

[IO.File]::WriteAllText((Join-Path $root "VERSION"), $Version, $utf8)
python tools/update_json.py
if ($LASTEXITCODE -ne 0) { throw "update.json failed" }

./tools/build.ps1 | Out-Null
./tools/build-shim.ps1 | Out-Null
./tools/build-ninefix.ps1 | Out-Null
./tools/build-testmod.ps1 | Out-Null
./tools/build-forge.ps1 | Out-Null
# The modern189 Forge in both launch modes, and the official Forge jar (agent fallback) once.
foreach ($run in @(if (-not $NoLaunch) { @{ flat = $false; official = $false }, @{ flat = $true; official = $false }, @{ flat = $true; official = $true } })) {
    $label = "flat=$($run.flat), official Forge=$($run.official)"
    ./tools/launch.ps1 -Flat:$run.flat -OfficialForge:$run.official -TimeoutSec 150 | Out-Null
    $pass = @(Get-Content run/last-launch.log | Select-String "RESULT .* PASS").Count
    if ($pass -ne 49) { throw "tests: $pass/49 PASS ($label)" }
    if (Get-Content run/last-launch.log, run/last-launch.log.err | Select-String "missing hook") { throw "missing hook ($label)" }
    $forge = if ($run.official) { "official build" } else { "modern189 build" }
    if (-not (Get-Content run/last-launch.log | Select-String "Forge: $forge")) { throw "wrong Forge jar ($label)" }
    "tests: $pass/49 PASS ($label)"
}
Remove-Item build/modern189-*-prism.zip -ErrorAction SilentlyContinue
python tools/build_prism.py
$zip = "build/modern189-$Version-prism.zip"
# The in-game updater on this zip: an older instance updated in place; also downloads the last published zip.
$published = ([regex]::Match((git show HEAD:update.json) -join "`n", '"1.8.9-latest": "([^"]+)"')).Groups[1].Value
$updater = java -cp build/boot.jar dev.modern189.boot.UpdaterTest $zip build/updater-test $published
$updater
if ($LASTEXITCODE -ne 0 -or -not ($updater -match "RESULT updater PASS")) { throw "updater test failed" }

$notes = $changelog -replace "(?s)^.*?\n## $([regex]::Escape($Version))\s*\n", "" -replace "(?s)\n## .*$", ""
$notesFile = Join-Path $root "build/release-notes.md"
[IO.File]::WriteAllText($notesFile, $notes.Trim() + "`n", $utf8)
if ($DryRun) { "dry run: $zip and build/release-notes.md ready"; return }

git add -A
$msgFile = Join-Path $env:TEMP "m189msg.txt"
[IO.File]::WriteAllText($msgFile, "${Version}: $Message`n`nCo-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`n", $utf8)
git commit -q -F $msgFile
git tag -a "v$Version" -m "modern189 $Version"
$env:GIT_TERMINAL_PROMPT = "0"
git push -q
git push -q origin "v$Version"
$ninefix = (Get-ChildItem build/ninefix-*.jar)[0].FullName
& $gh release create "v$Version" $zip $ninefix --title "modern189 $Version" --notes-file $notesFile @(if (-not $Stable) { "--prerelease" })
