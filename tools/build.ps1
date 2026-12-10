# Compile boot/src into build/boot.jar (Java 25).
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root "build\classes"
Remove-Item -Recurse -Force $out -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $out | Out-Null
$srcs = Get-ChildItem -Recurse (Join-Path $root "boot\src") -Filter *.java | ForEach-Object FullName
$libs = Get-ChildItem -Recurse (Join-Path $root "boot\lib") -Filter *.jar -ErrorAction SilentlyContinue | ForEach-Object FullName
$javacArgs = @("--release", "25", "-d", $out)
if ($libs) { $javacArgs += @("-cp", ($libs -join ";")) }
$argfile = Join-Path $root "build\javac.args"
($javacArgs + $srcs) | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' } | Set-Content -Encoding ascii $argfile
javac "@$argfile"
if ($LASTEXITCODE -ne 0) { throw "javac failed" }
Copy-Item (Join-Path $root "VERSION") (Join-Path $out "modern189.version")
$manifest = Join-Path $root "boot\resources\META-INF\MANIFEST.MF"
jar --create --file (Join-Path $root "build\boot.jar") --manifest $manifest -C $out .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
"built build/boot.jar"
