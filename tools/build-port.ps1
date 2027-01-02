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
foreach ($needed in $forge, $game) { if (-not (Test-Path $needed)) { throw "$needed is missing" } }
New-Item -ItemType Directory -Force $build | Out-Null
$libs = @("com\google\code\gson\gson\2.2.4\gson-2.2.4.jar", "com\google\guava\guava\17.0\guava-17.0.jar",
  "org\apache\logging\log4j\log4j-api\2.0-beta9\log4j-api-2.0-beta9.jar", "org\apache\commons\commons-lang3\3.3.2\commons-lang3-3.3.2.jar",
  "com\mojang\authlib\1.5.21\authlib-1.5.21.jar", "commons-io\commons-io\2.4\commons-io-2.4.jar") |
  ForEach-Object { "$L\$_" }
$cp = (@($game) + $libs) -join ";"
$version = (Get-Content (Join-Path $port "VERSION") -Raw).Trim()

function Build-Jar([string]$from, [string]$resources, [string]$with, [string]$jar) {
  $classes = Join-Path $build "classes"; $out = Join-Path $build "out"
  Remove-Item -Recurse -Force $classes, $out -ErrorAction SilentlyContinue
  $sources = Get-ChildItem -Recurse $from -Filter *.java | ForEach-Object FullName
  javac --release 8 -nowarn -Xlint:-options -encoding UTF-8 -cp "$cp;$with" -d $classes $sources
  if ($LASTEXITCODE -ne 0) { throw "javac failed" }
  $above = @($mcp, $forge) + @(if ($with) { $with }) # where the renamed classes inherit from
  java -cp $asm (Join-Path $root "corvid\tools\McpTools.java") reobf $classes (Join-Path $named "srg-1.8.9.srg") (Join-Path $named "mcp") $out $above
  if ($LASTEXITCODE -ne 0) { throw "reobf failed" }
  if ($resources) {
    Copy-Item -Recurse "$resources\*" $out
    Copy-Item (Join-Path $port "LICENSE") $out
    $info = Join-Path $out "mcmod.info"
    [IO.File]::WriteAllText($info, ([IO.File]::ReadAllText($info) -replace '\$\{version\}', $version), (New-Object Text.UTF8Encoding $false))
    # Forge reads it for a @Mod without a version.
    [IO.File]::WriteAllText((Join-Path $out "version.properties"), "$((ConvertFrom-Json ([IO.File]::ReadAllText($info)))[0].modid).version=$version`n")
  }
  jar --create --file $jar -C $out .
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
  $all = Get-ChildItem (Join-Path $Work "gradle\caches\modules-2") -Recurse -Filter *.jar | Where-Object Name -notmatch "sources|gradle|ForgeGradle" | ForEach-Object FullName
  $env:CLASSPATH = (@((Join-Path $build "classes"), $mod, $game) + $libs + $all + @(Join-Path $root "run\versions\1.8.9\1.8.9.jar")) -join ";" # the last one for its language file
  Start-Process $java8 -ArgumentList "-Djava.awt.headless=true", "tehnut.resourceful.crops.HeadlessTest" -NoNewWindow -Wait `
    -RedirectStandardOutput (Join-Path $build "headless.log") -RedirectStandardError (Join-Path $build "headless.err")
  $env:CLASSPATH = $null
  $result = Select-String -Path (Join-Path $build "headless.log") -Pattern "RESULT"
  $result | ForEach-Object Line
  if (-not ($result | Where-Object Line -like "*RESULT crops PASS*")) { throw "the test failed, see $build\headless.log and .err" }
}
