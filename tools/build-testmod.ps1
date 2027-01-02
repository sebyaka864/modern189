# Build the smoke-test mod (Java 8 bytecode, like real 1.8.9 mods) into run/game/mods.
$root = Split-Path -Parent $PSScriptRoot
$L = Join-Path $root "run\libraries"
# Compiled against fmlplugin's SRG-named stubs and its fixes too: run build-shim.ps1 first.
$cp = @(
  # and against LWJGL 2, as mods are.
  "$L\org\lwjgl\lwjgl\lwjgl\2.9.4-nightly-20150209\lwjgl-2.9.4-nightly-20150209.jar",
  "$L\org\lwjgl\lwjgl\lwjgl_util\2.9.4-nightly-20150209\lwjgl_util-2.9.4-nightly-20150209.jar",
  (Join-Path $root "build\fmlplugin-stubs"), (Join-Path $root "build\fmlplugin"),
  "$L\net\minecraftforge\forge\1.8.9-11.15.1.2318-1.8.9\forge-1.8.9-11.15.1.2318-1.8.9-universal.jar",
  (Join-Path $root "run\versions\1.8.9\1.8.9.jar"),
  # compile against the Log4j API real 1.8.9 mods were built with (binary compatibility test)
  "$L\org\apache\logging\log4j\log4j-api\2.0-beta9\log4j-api-2.0-beta9.jar",
  "$L\com\google\guava\guava\17.0\guava-17.0.jar", "$L\net\sf\trove4j\trove4j\3.0.3\trove4j-3.0.3.jar",
  "$L\io\netty\netty-all\4.0.23.Final\netty-all-4.0.23.Final.jar",
  # WindowTest asks GLFW about the window itself
  "$L\org\lwjgl\lwjgl\3.4.3\lwjgl-3.4.3.jar", "$L\org\lwjgl\lwjgl-glfw\3.4.3\lwjgl-glfw-3.4.3.jar",
  # and the keyboard behind LWJGL 2's
  (Join-Path $root "build\lwjgl2shim.jar")
) -join ";"
$out = Join-Path $root "build\testmod"
Remove-Item -Recurse -Force $out -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $out | Out-Null
# Stubs for JDK 8 classes removed since (sun.misc.BASE64*, sun.reflect.Reflection): compile only, not packaged.
$stubs = Join-Path $root "build\testmod-stubs"
Remove-Item -Recurse -Force $stubs -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $stubs | Out-Null
$stubSrcs = Get-ChildItem -Recurse (Join-Path $root "testmod\stubs") -Filter *.java | ForEach-Object FullName
javac --release 8 -nowarn -Xlint:-options -d $stubs $stubSrcs
if ($LASTEXITCODE -ne 0) { throw "javac (stubs) failed" }
$srcs = Get-ChildItem -Recurse (Join-Path $root "testmod\src") -Filter *.java | ForEach-Object FullName
javac --release 8 -nowarn -Xlint:-options -cp "$cp;$stubs" -d $out $srcs
if ($LASTEXITCODE -ne 0) { throw "javac failed" }
$mods = Join-Path $root "run\game\mods"
New-Item -ItemType Directory -Force $mods | Out-Null
jar --create --file (Join-Path $mods "m189test.jar") -C $out .
"built run/game/mods/m189test.jar"
