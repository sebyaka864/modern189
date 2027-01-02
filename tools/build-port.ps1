# Builds build/ports/<name>-1.8.9-<version>.jar, a mod ported in ports/<name>; -Test also runs its test
# without a game and builds the one for the game into build/ports/test.
# Compiled against modern189's own Forge with readable names, then renamed as Corvid's mod is:
# tools/build-forge.ps1 and corvid/tools/build.ps1 must have run once.
param([Parameter(Mandatory)][string]$Name, [switch]$Test, [string]$Work = (Join-Path $env:LOCALAPPDATA "m189forge"))
$ErrorActionPreference = "Continue"
$root = Split-Path -Parent $PSScriptRoot
$port = Join-Path $root "ports\$Name"
$named = Join-Path $root "corvid\build"
$L = Join-Path $root "run\libraries"
$build = Join-Path $root "build\ports"
$mcp = Join-Path $named "minecraft-1.8.9-mcp.jar"
$forge = Join-Path $named "forge-1.8.9-mcp.jar"
$asm = "$L\org\ow2\asm\asm-all\5.0.3\asm-all-5.0.3.jar"
$game = Join-Path $Work "src\build\localCache\Forge\recompiled.jar"
# The names that jar has: Forge's own choice, older than the ones Corvid is written with.
$names = Join-Path $Work "gradle\caches\minecraft\de\oceanlabs\mcp\mcp_stable\20"
foreach ($needed in $forge, $game, $names) { if (-not (Test-Path $needed)) { throw "$needed is missing" } }
New-Item -ItemType Directory -Force $build | Out-Null
$libs = @("com\google\code\gson\gson\2.2.4\gson-2.2.4.jar", "com\google\guava\guava\17.0\guava-17.0.jar",
  "org\apache\logging\log4j\log4j-api\2.0-beta9\log4j-api-2.0-beta9.jar", "org\apache\commons\commons-lang3\3.3.2\commons-lang3-3.3.2.jar",
  "com\mojang\authlib\1.5.21\authlib-1.5.21.jar", "commons-io\commons-io\2.4\commons-io-2.4.jar") |
  ForEach-Object { "$L\$_" }
$all = Get-ChildItem (Join-Path $Work "gradle\caches\modules-2") -Recurse -Filter *.jar | Where-Object Name -notmatch "sources|gradle|ForgeGradle" | ForEach-Object FullName
# A mod's access transformer: Forge applies it in the game, here the compiler needs it.
$at = Get-ChildItem (Join-Path $port "resources") -Recurse -Filter *_at.cfg -ErrorAction SilentlyContinue
if ($at) {
  $wide = Join-Path $build "game-$Name.jar"
  java -cp $asm (Join-Path $PSScriptRoot "WidenAccess.java") $at.FullName $names $game $wide
  if ($LASTEXITCODE -ne 0) { throw "access transformer failed" }
  $game = $wide
}
$cp = (@($game) + $libs + $all) -join ";"
$version = (Get-Content (Join-Path $port "VERSION") -Raw).Trim()

function Build-Jar([string]$from, [string]$resources, [string]$with, [string]$jar) {
  $classes = Join-Path $build "classes"; $out = Join-Path $build "out"
  Remove-Item -Recurse -Force $classes, $out -ErrorAction SilentlyContinue
  $src = Join-Path $build "src"
  Remove-Item -Recurse -Force $src -ErrorAction SilentlyContinue
  Copy-Item -Recurse $from $src
  if (-not $resources) { Copy-Item -Recurse -Force (Join-Path $root "ports\test\*") $src } # what all ports' tests share
  $sources = Get-ChildItem -Recurse $src -Filter *.java | ForEach-Object {
    $text = [IO.File]::ReadAllText($_.FullName)
    if ($text.Contains("@VERSION@")) { [IO.File]::WriteAllText($_.FullName, $text.Replace("@VERSION@", $version), (New-Object Text.UTF8Encoding $false)) }
    '"' + ($_.FullName -replace '\\', '/') + '"'
  }
  $list = Join-Path $build "sources.txt"
  [IO.File]::WriteAllLines($list, [string[]]$sources)
  javac --release 8 -nowarn -Xlint:-options -encoding UTF-8 -cp "$cp;$with" -d $classes "@$list"
  if ($LASTEXITCODE -ne 0) { throw "javac failed" }
  $above = @($mcp, $forge) + @(if ($with) { $with }) # where the renamed classes inherit from
  java -cp $asm (Join-Path $root "corvid\tools\McpTools.java") reobf $classes (Join-Path $named "srg-1.8.9.srg") $names $out $above
  if ($LASTEXITCODE -ne 0) { throw "reobf failed" }
  if ($resources) {
    Copy-Item -Recurse "$resources\*" $out
    Copy-Item (Join-Path $port "LICENSE") $out
    # Forge looks for it nowhere else.
    if ($at) { New-Item -ItemType Directory -Force "$out\META-INF" | Out-Null; Move-Item "$out\$($at.Name)" "$out\META-INF" }
    $info = Join-Path $out "mcmod.info"
    [IO.File]::WriteAllText($info, ([IO.File]::ReadAllText($info) -replace '\$\{version\}', $version), (New-Object Text.UTF8Encoding $false))
    # Forge reads it for a @Mod without a version.
    [IO.File]::WriteAllText((Join-Path $out "version.properties"), "$((ConvertFrom-Json ([IO.File]::ReadAllText($info)))[0].modid).version=$version`n")
  }
  $manifest = Join-Path $build "manifest.txt"
  [IO.File]::WriteAllText($manifest, $(if ($resources -and $at) { "FMLAT: $($at.Name)`n" }
    if ($resources -and (Test-Path (Join-Path $port "MANIFEST"))) { [IO.File]::ReadAllText((Join-Path $port "MANIFEST")) -replace "`r" }) -join "")
  jar --create --file $jar --manifest $manifest -C $out .
  if ($LASTEXITCODE -ne 0) { throw "jar failed" }
  "built $jar"
}

$jar = Join-Path $build "$Name-1.8.9-$version.jar"
Build-Jar (Join-Path $port "src") (Join-Path $port "resources") "" $jar
if ($Test) {
  # The mod as compiled, before its names were changed.
  $mod = Join-Path $build "mod-named.jar"
  jar --create --file $mod -C (Join-Path $build "classes") .
  New-Item -ItemType Directory -Force (Join-Path $build "test") | Out-Null
  Build-Jar (Join-Path $port "test") "" $mod (Join-Path $build "test\$Name-test.jar")
  # Java 8 and the libraries the game came with, as the named classes are not patched by modern189's agent.
  $java8 = (Get-ChildItem (Join-Path $Work "jdk8") -Recurse -Filter java.exe | Where-Object FullName -like "*\bin\java.exe" | Select-Object -First 1).FullName
  $env:CLASSPATH = (@((Join-Path $build "classes"), $mod, $game) + $libs + $all + @(Join-Path $root "run\versions\1.8.9\1.8.9.jar")) -join ";" # the last one for its language file
  $main = (Get-ChildItem -Recurse (Join-Path $port "test") -Filter HeadlessTest.java).FullName.Substring((Join-Path $port "test").Length + 1) -replace '\.java$' -replace '\\', '.'
  $run = Start-Process $java8 -ArgumentList "-Djava.awt.headless=true", $main -NoNewWindow -Wait -PassThru `
    -RedirectStandardOutput (Join-Path $build "headless.log") -RedirectStandardError (Join-Path $build "headless.err")
  $env:CLASSPATH = $null
  $result = Select-String -Path (Join-Path $build "headless.log") -Pattern "RESULT"
  $result | ForEach-Object Line
  if (-not $result -or $run.ExitCode -ne 0) { throw "the test failed, see $build\headless.log and .err" }
}
