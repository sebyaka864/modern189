# Build the Mixin 0.7 test mod into run/game/mods/m189mixin.jar. Like real 1.8.9 client mods, it shades
# Mixin 0.7.11 (third_party/mixin/mixin-0.7.11.jar, from repo.spongepowered.org) and starts it via MixinTweaker.
param([switch]$Remove)
$root = Split-Path -Parent $PSScriptRoot
$jarOut = Join-Path $root "run\game\mods\m189mixin.jar"
if ($Remove) { Remove-Item -Force $jarOut -ErrorAction SilentlyContinue; "removed $jarOut"; return }
$L = Join-Path $root "run\libraries"
$mixin = Join-Path $root "third_party\mixin\mixin-0.7.11.jar"
if (-not (Test-Path $mixin)) {
  New-Item -ItemType Directory -Force (Split-Path $mixin) | Out-Null
  Invoke-WebRequest -UseBasicParsing -OutFile $mixin `
    "https://repo.spongepowered.org/repository/maven-public/org/spongepowered/mixin/0.7.11-SNAPSHOT/mixin-0.7.11-20180703.121122-1.jar"
}
$cp = @(
  "$L\net\minecraftforge\forge\1.8.9-11.15.1.2318-1.8.9\forge-1.8.9-11.15.1.2318-1.8.9-universal.jar",
  $mixin
) -join ";"
$out = Join-Path $root "build\mixintest"
Remove-Item -Recurse -Force $out -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $out | Out-Null
$srcs = Get-ChildItem -Recurse (Join-Path $root "mixintest\src") -Filter *.java | ForEach-Object FullName
javac --release 8 -nowarn -Xlint:-options -proc:none -cp $cp -d $out $srcs
if ($LASTEXITCODE -ne 0) { throw "javac failed" }
# shade Mixin (without its manifest and signatures)
Push-Location $out
jar --extract --file $mixin
Pop-Location
# keep META-INF/services (Mixin finds its LaunchWrapper service there); drop manifest and signatures
Get-ChildItem (Join-Path $out "META-INF") -File -ErrorAction SilentlyContinue | Remove-Item -Force
Copy-Item (Join-Path $root "mixintest\resources\mixins.m189.json") $out
jar --create --file $jarOut --manifest (Join-Path $root "mixintest\resources\META-INF\MANIFEST.MF") -C $out .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
"built run/game/mods/m189mixin.jar"
