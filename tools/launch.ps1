# Launch Forge 1.8.9 client from ./run. Extra JVM args via -JvmArgs, extra classpath (prepended) via -ExtraCp.
param([string[]]$JvmArgs = @(), [string]$ExtraCp = "", [int]$TimeoutSec = 0, [switch]$Lwjgl2, [string]$Memory = "4G", [switch]$Flat, [switch]$OfficialForge)
$root = Split-Path -Parent $PSScriptRoot
$run = Join-Path $root "run"
$bootJar = Join-Path $root "build\boot.jar"
$cp = $bootJar
if ($ExtraCp) { $cp = "$ExtraCp;$cp" }
$opens = @("java.base/java.lang", "java.base/java.lang.reflect", "java.base/java.lang.invoke", "java.base/java.util",
  "java.base/java.io", "java.base/java.nio", "java.base/sun.nio.ch", "java.base/java.net", "java.base/jdk.internal.misc",
  "java.base/jdk.internal.loader", "java.base/java.security", "java.desktop/sun.awt", "java.desktop/java.awt") |
  ForEach-Object { "--add-opens=$_=ALL-UNNAMED" }
$cpFile = Join-Path $run $(if ($Lwjgl2) { "classpath-lwjgl2.txt" } else { "classpath.txt" })
# The modern189 Forge build (tools/build-forge.ps1) replaces the official jar unless -OfficialForge.
$forgeJar = Join-Path $root "build\forge-1.8.9-11.15.1.2318-1.8.9-universal.jar"
if (-not $OfficialForge -and (Test-Path $forgeJar)) {
  $entries = (Get-Content $cpFile -Raw).Trim() -split ";" | ForEach-Object {
    if ($_ -like "*forge-1.8.9-11.15.1.2318-1.8.9-universal.jar") { $forgeJar } else { $_ } }
  $cpFile = Join-Path $root "build\classpath-launch.txt"
  [IO.File]::WriteAllText($cpFile, ($entries -join ";"), (New-Object Text.UTF8Encoding $false))
}
# -Flat launches like Prism Launcher: every library on -cp, no -Dm189.classpath.
$cpArg = @(if (-not $Flat) { "-Dm189.classpath=$cpFile" }) + @(if ($OfficialForge) { "-Dm189test.officialForge=true" })
if ($Flat) { $cp = (Get-Content $cpFile -Raw).Trim() }
$JvmArgs = @("-javaagent:$bootJar") + $cpArg + @(
  "--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow", "-Djdk.util.zip.disableZip64ExtraFieldValidation=true") + $opens + $JvmArgs
$game = Join-Path $run "game"
New-Item -ItemType Directory -Force $game | Out-Null
# GC per https://exa.y2k.diy/newsitetmp/jvm-args for Java 25: ZGC (generational) + compact object headers,
# Xms = Xmx to avoid heap resizing. Nothing else: the JVM defaults are already tuned.
$argsList = @("-Xms$Memory", "-Xmx$Memory", "-XX:+UseZGC", "-XX:+UseCompactObjectHeaders", "-XX:+UseStringDeduplication","-Djava.library.path=$(Join-Path $run 'natives')") + $JvmArgs + @(
  "-cp", $cp, "dev.modern189.boot.Boot",
  "--username", "Dev", "--version", "1.8.9", "--gameDir", $game,
  "--assetsDir", (Join-Path $run "assets"), "--assetIndex", "1.8",
  "--uuid", "00000000000000000000000000000000", "--accessToken", "0",
  "--userProperties", "{}", "--userType", "legacy",
  "--tweakClass", "net.minecraftforge.fml.common.launcher.FMLTweaker")
$log = Join-Path $run "last-launch.log"
$p = Start-Process java -ArgumentList ($argsList | ForEach-Object { '"' + $_ + '"' }) -WorkingDirectory $game -NoNewWindow -PassThru -RedirectStandardOutput $log -RedirectStandardError "$log.err"
if ($TimeoutSec -gt 0) {
  if (-not $p.WaitForExit($TimeoutSec * 1000)) { Stop-Process -Id $p.Id -Force; "TIMEOUT (still running after $TimeoutSec s)" }
} else { $p.WaitForExit() }
"exit: $($p.ExitCode)"
