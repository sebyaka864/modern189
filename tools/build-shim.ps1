# Compile the compatibility shims that go on the game classpath:
#   lwjgl2shim/ -> build/lwjgl2shim.jar  (LWJGL 2 API on LWJGL 3)
#   log4jshim/  -> build/log4jshim.jar   (Log4j 2.0-beta9 API on modern Log4j 2)
#   guavashim/  -> build/guavashim.jar   (Guava 17 API removed from modern Guava)
# Java 8 bytecode: FML scans classpath jars with ASM 5, which cannot read newer class files.
$root = Split-Path -Parent $PSScriptRoot
$L = Join-Path $root "run\libraries"
$shims = @(
  @{ name = "lwjgl2shim"; cp = (Get-Content (Join-Path $root "run\lwjgl3-compile.txt") -Raw).Trim() },
  @{ name = "log4jshim"; cp = (@("$L\org\apache\logging\log4j\log4j-api\2.24.3\log4j-api-2.24.3.jar",
                                "$L\org\apache\logging\log4j\log4j-core\2.24.3\log4j-core-2.24.3.jar") -join ";") },
  @{ name = "guavashim"; cp = "$L\com\google\guava\guava\33.4.0-jre\guava-33.4.0-jre.jar" }
)
foreach ($s in $shims) {
  $out = Join-Path $root "build\$($s.name)"
  Remove-Item -Recurse -Force $out -ErrorAction SilentlyContinue
  New-Item -ItemType Directory -Force $out | Out-Null
  $srcs = Get-ChildItem -Recurse (Join-Path $root "$($s.name)\src") -Filter *.java | ForEach-Object FullName
  $argfile = Join-Path $root "build\$($s.name)-javac.args"
  (@("--release", "8", "-nowarn", "-Xlint:none", "-encoding", "UTF-8", "-cp", $s.cp, "-d", $out) + $srcs) |
    ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' } | Set-Content -Encoding ascii $argfile
  javac "@$argfile" 2>&1 | Where-Object { $_ -notmatch "^(warning|Note|\d+ warning)" }
  if ($LASTEXITCODE -ne 0) { throw "javac failed for $($s.name)" }
  jar --create --file (Join-Path $root "build\$($s.name).jar") -C $out .
  "built build/$($s.name).jar"
}
