"""Build build/modern189-<version>-prism.zip: a Prism Launcher / MultiMC instance to import.

Minecraft 1.8.9 comes from the launcher's own metadata. Local patches do the rest: patches/net.minecraftforge.json
is the launcher's Forge 11.15.1.2318 component with the modern189 Forge build as its jar,
patches/org.lwjgl.json swaps LWJGL 2 for LWJGL 3 plus the LWJGL 2 API shim, and patches/dev.modern189.json
loads the agent, sets the entry point and brings current Log4j, Guava and commons libraries (when a library
is listed twice the launcher keeps the higher version).
"""
import hashlib
import json
import os
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BUILD = os.path.join(ROOT, "build")
VERSION = open(os.path.join(ROOT, "VERSION")).read().strip()
MAVEN = "https://repo1.maven.org/maven2/"
LWJGL = "3.4.3"
LWJGL_META = "https://meta.prismlauncher.org/v1/org.lwjgl3/%s.json" % LWJGL
LWJGL_MODULES = ("lwjgl", "lwjgl-glfw", "lwjgl-opengl", "lwjgl-openal")
FORGE_META = "https://meta.prismlauncher.org/v1/net.minecraftforge/11.15.1.2318.json"
FORGE_JAR = "forge-1.8.9-11.15.1.2318-1.8.9-universal.jar"
# The version in the file name lets the in-game updater add a new Forge jar while the old one is open.
FORGE_LOCAL = "net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9:universal-m189-%s" % VERSION
FORGE_LOCAL_FILE = "forge-1.8.9-11.15.1.2318-1.8.9-universal-m189-%s.jar" % VERSION

# zip64: newer Java refuses archives with an odd extra field, as some old mods and protected resource packs have; Java 8 took them.
JVM_ARGS = ["--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow", "-Djdk.util.zip.disableZip64ExtraFieldValidation=true"] + [
    "--add-opens=%s=ALL-UNNAMED" % m for m in (
        "java.base/java.lang", "java.base/java.lang.reflect", "java.base/java.lang.invoke", "java.base/java.util",
        "java.base/java.io", "java.base/java.nio", "java.base/sun.nio.ch", "java.base/java.net",
        "java.base/jdk.internal.misc", "java.base/jdk.internal.loader", "java.base/java.security",
        "java.desktop/sun.awt", "java.desktop/java.awt")]

LIBRARIES = [
    "org.apache.logging.log4j:log4j-api:2.24.3",
    "org.apache.logging.log4j:log4j-core:2.24.3",
    "com.google.guava:guava:33.4.0-jre",
    "com.google.guava:failureaccess:1.0.2",
    "org.apache.commons:commons-lang3:3.17.0",
    "commons-io:commons-io:2.16.1",
    "org.apache.commons:commons-compress:1.27.1",
    "javax.annotation:javax.annotation-api:1.3.2",
    "org.scala-lang:scala-library:2.11.12",
    "org.scala-lang:scala-reflect:2.11.12",
    "org.scala-lang:scala-compiler:2.11.12",
]

LOCAL_JARS = {"boot": "boot.jar", "lwjgl2shim": "lwjgl2shim.jar", "log4jshim": "log4jshim.jar", "guavashim": "guavashim.jar",
              "fmlplugin": "fmlplugin.jar"}

INSTANCE_CFG = """InstanceType=OneSix
name=modern189
iconKey=default
OverrideJavaArgs=true
JvmArgs=-XX:+UseZGC -XX:+UseCompactObjectHeaders -XX:+UseStringDeduplication
OverrideMemory=true
MinMemAlloc=4096
MaxMemAlloc=4096
IgnoreJavaCompatibility=true
"""


def local(name):
    return {"name": "dev.modern189:%s:%s" % (name, VERSION), "MMC-hint": "local"}


def maven(name):
    group, artifact, version = name.split(":")
    path = "%s/%s/%s/%s-%s.jar" % (group.replace(".", "/"), artifact, version, artifact, version)
    with open(os.path.join(ROOT, "run", "libraries", path), "rb") as f:
        data = f.read()
    return {"name": name, "downloads": {"artifact": {
        "url": MAVEN + path, "sha1": hashlib.sha1(data).hexdigest(), "size": len(data)}}}


def maven_remote(group_path, artifact, classifier):
    """A Maven Central artifact by URL, with the checksum and size Maven publishes; None if it is not there."""
    path = "%s/%s/%s/%s-%s%s.jar" % (group_path, artifact, LWJGL, artifact, LWJGL, "-" + classifier if classifier else "")
    try:
        with urllib.request.urlopen(MAVEN + path + ".sha1") as r:
            sha1 = r.read().decode().split()[0]
        with urllib.request.urlopen(urllib.request.Request(MAVEN + path, method="HEAD")) as r:
            size = int(r.headers["Content-Length"])
    except urllib.error.HTTPError:
        return None
    return {"url": MAVEN + path, "sha1": sha1, "size": size}


def lwjgl_patch():
    with urllib.request.urlopen(LWJGL_META) as r:
        meta = json.load(r)
    libs = [lib for lib in meta["libraries"] if lib["name"].split(":")[1].split("-natives-")[0] in LWJGL_MODULES]
    # The launcher's LWJGL follows Mojang's set, which dropped GLFW for SDL; the shim needs GLFW, so a module the
    # metadata lacks comes from Maven Central, its natives under the same per-system rules as LWJGL's own.
    present = {lib["name"].split(":")[1].split("-natives-")[0] for lib in libs}
    for module in LWJGL_MODULES:
        if module in present:
            continue
        libs.append({"name": "org.lwjgl:%s:%s" % (module, LWJGL),
                     "downloads": {"artifact": maven_remote("org/lwjgl", module, None)}})
        for core in meta["libraries"]:
            artifact = core["name"].split(":")[1]
            if not artifact.startswith("lwjgl-natives-"):
                continue
            system = artifact[len("lwjgl-natives-"):]
            download = maven_remote("org/lwjgl", module, "natives-" + system)
            if download is None:
                continue
            libs.append({"name": "org.lwjgl:%s-natives-%s:%s" % (module, system, LWJGL),
                         "downloads": {"artifact": download}, "rules": core["rules"]})
    for module in LWJGL_MODULES:
        names = [lib["name"] for lib in libs]
        if "org.lwjgl:%s:%s" % (module, LWJGL) not in names or "org.lwjgl:%s-natives-windows:%s" % (module, LWJGL) not in names:
            raise SystemExit("LWJGL %s: %s missing from the instance" % (LWJGL, module))
    return {"formatVersion": 1, "uid": "org.lwjgl", "name": "LWJGL 3 (modern189)", "version": LWJGL,
            "order": -1, "type": "release", "libraries": [local("lwjgl2shim")] + libs}


def forge_patch():
    """The launcher's Forge component, with the modern189 Forge build (tools/build-forge.ps1) as its jar."""
    with urllib.request.urlopen(FORGE_META) as r:
        meta = json.load(r)
    libs = [{"name": FORGE_LOCAL, "MMC-hint": "local"} if lib["name"].startswith("net.minecraftforge:forge:") else lib
            for lib in meta["libraries"]]
    if libs == meta["libraries"]:
        raise SystemExit("Forge library not found in " + FORGE_META)
    meta["libraries"] = libs
    meta["name"] = "Forge (modern189)"
    return meta


def modern189_patch():
    return {"formatVersion": 1, "uid": "dev.modern189", "name": "modern189", "version": VERSION, "order": 20,
            "type": "release", "requires": [{"uid": "net.minecraft", "equals": "1.8.9"}],
            "compatibleJavaMajors": [25], "compatibleJavaName": "java-runtime-epsilon",
            "mainClass": "dev.modern189.boot.Boot", "+traits": ["FirstThreadOnMacOS"],
            "+agents": [local("boot")], "+jvmArgs": JVM_ARGS,
            "libraries": [local("log4jshim"), local("guavashim"), local("fmlplugin")] + [maven(n) for n in LIBRARIES]}


def mmc_pack():
    def comp(uid, version, name, **extra):
        return dict({"uid": uid, "version": version, "cachedName": name, "cachedVersion": version}, **extra)
    return {"formatVersion": 1, "components": [
        comp("org.lwjgl", LWJGL, "LWJGL 3 (modern189)"),
        comp("net.minecraft", "1.8.9", "Minecraft", important=True),
        comp("net.minecraftforge", "11.15.1.2318", "Forge (modern189)"),
        comp("dev.modern189", VERSION, "modern189"),
    ]}


def main():
    for jar in LOCAL_JARS.values():
        if not os.path.isfile(os.path.join(BUILD, jar)):
            raise SystemExit("missing build/%s: run tools/build.ps1 and tools/build-shim.ps1 first" % jar)
    if not os.path.isfile(os.path.join(BUILD, FORGE_JAR)):
        raise SystemExit("missing build/%s: run tools/build-forge.ps1 first" % FORGE_JAR)
    out = os.path.join(BUILD, "modern189-%s-prism.zip" % VERSION)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modern189/instance.cfg", INSTANCE_CFG)
        z.write(os.path.join(ROOT, "LICENSE"), "modern189/LICENSE.txt")
        z.write(os.path.join(ROOT, "lwjgl2shim", "LICENSE-legacy-lwjgl3"), "modern189/LGPL-2.1.txt")
        z.writestr("modern189/mmc-pack.json", json.dumps(mmc_pack(), indent=2))
        z.writestr("modern189/patches/org.lwjgl.json", json.dumps(lwjgl_patch(), indent=2))
        z.writestr("modern189/patches/dev.modern189.json", json.dumps(modern189_patch(), indent=2))
        z.writestr("modern189/patches/net.minecraftforge.json", json.dumps(forge_patch(), indent=2))
        z.write(os.path.join(BUILD, FORGE_JAR), "modern189/libraries/" + FORGE_LOCAL_FILE)
        for name, jar in LOCAL_JARS.items():
            z.write(os.path.join(BUILD, jar), "modern189/libraries/%s-%s.jar" % (name, VERSION))
    print("built " + os.path.relpath(out, ROOT))


if __name__ == "__main__":
    main()
