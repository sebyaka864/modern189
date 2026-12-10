# Builds build/ninefix.jar: a standalone Forge 1.8.9 coremod, Java 8 bytecode, so it also runs on plain Forge.
# The stubs give the compiler the SRG names the game uses at runtime; they are not packaged.
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$libs = Join-Path $root "run\libraries"
$cp = @(
    (Get-ChildItem -Recurse $libs -Filter "launchwrapper-1.12.jar")[0].FullName,
    (Get-ChildItem -Recurse $libs -Filter "asm-all-5.0.3.jar")[0].FullName,
    (Get-ChildItem -Recurse $libs -Filter "forge-1.8.9-11.15.1.2318-1.8.9-universal.jar")[0].FullName,
    (Get-ChildItem -Recurse $libs -Filter "guava-17.0.jar")[0].FullName,
    (Get-ChildItem -Recurse $libs -Filter "log4j-api-2.0-beta9.jar")[0].FullName
)
$stubOut = Join-Path $root "build\ninefix-stubs"
$out = Join-Path $root "build\ninefix"
Remove-Item -Recurse -Force $stubOut, $out -ErrorAction SilentlyContinue
$stubs = Get-ChildItem -Recurse (Join-Path $root "ninefix\stubs") -Filter *.java | ForEach-Object FullName
javac --release 8 -nowarn -cp ($cp -join ";") -d $stubOut @stubs
if ($LASTEXITCODE -ne 0) { throw "stubs failed" }
$srcs = Get-ChildItem -Recurse (Join-Path $root "ninefix\src") -Filter *.java | ForEach-Object FullName
javac --release 8 -nowarn -Xlint:-options -cp ((@($stubOut) + $cp) -join ";") -d $out @srcs
if ($LASTEXITCODE -ne 0) { throw "javac failed" }
$version = (Get-Content (Join-Path $root "ninefix\VERSION") -Raw).Trim()
[IO.File]::WriteAllText((Join-Path $out "ninefix.version"), $version, (New-Object Text.UTF8Encoding $false))
$manifest = Join-Path $root "build\ninefix-manifest.txt"
[IO.File]::WriteAllText($manifest, "FMLCorePlugin: ninefix.NineFixPlugin`n", (New-Object Text.UTF8Encoding $false))
$jar = Join-Path $root "build\ninefix-$version.jar"
Remove-Item (Join-Path $root "build\ninefix-*.jar") -ErrorAction SilentlyContinue
jar --create --file $jar --manifest $manifest -C $out .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
$mods = Join-Path $root "run\game\mods"
Remove-Item (Join-Path $mods "ninefix-*.jar") -ErrorAction SilentlyContinue
Copy-Item $jar $mods
"built $jar"
