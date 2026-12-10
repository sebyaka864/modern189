"""Download Minecraft 1.8.9 + Forge 1.8.9 into ./run (libraries, natives, assets)."""
import json, os, sys, zipfile, hashlib, urllib.request
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RUN = os.path.join(ROOT, "run")
LIBS = os.path.join(RUN, "libraries")
NATIVES = os.path.join(RUN, "natives")
ASSETS = os.path.join(RUN, "assets")
MC = "1.8.9"
FORGE = "1.8.9-11.15.1.2318-1.8.9"
FORGE_URL = f"https://maven.minecraftforge.net/net/minecraftforge/forge/{FORGE}/forge-{FORGE}-universal.jar"
UA = {"User-Agent": "forge189-modern-setup"}
LWJGL3 = "3.3.6"
LOG4J = "2.24.3"
GUAVA = "33.4.0-jre"
SCALA = "2.11.12"
SCALA_CORE = ("scala-library", "scala-reflect", "scala-compiler")


def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
        return r.read()


def fetch(url, dest, sha1=None):
    if os.path.exists(dest) and (sha1 is None or hashlib.sha1(open(dest, "rb").read()).hexdigest() == sha1):
        return dest
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    data = get(url)
    if sha1 and hashlib.sha1(data).hexdigest() != sha1:
        raise RuntimeError(f"sha1 mismatch: {url}")
    with open(dest, "wb") as f:
        f.write(data)
    return dest


def maven_path(name):
    parts = name.split(":")
    g, a, v = parts[0], parts[1], parts[2]
    cls = f"-{parts[3]}" if len(parts) > 3 else ""
    return f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}{cls}.jar"


def allowed(lib):
    rules = lib.get("rules")
    if not rules:
        return True
    ok = False
    for r in rules:
        os_name = r.get("os", {}).get("name")
        if os_name is None or os_name == "windows":
            ok = r["action"] == "allow"
    return ok


def main():
    os.makedirs(RUN, exist_ok=True)
    classpath = []

    # --- vanilla ---
    manifest = json.loads(get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
    vurl = next(v["url"] for v in manifest["versions"] if v["id"] == MC)
    vjson = json.loads(get(vurl))
    json.dump(vjson, open(os.path.join(RUN, f"{MC}.json"), "w"), indent=1)

    jobs = []
    lwjgl2 = []  # LWJGL 2 jars: only on the fallback classpath (classpath-lwjgl2.txt)
    for lib in vjson["libraries"]:
        if not allowed(lib):
            continue
        dl = lib.get("downloads", {})
        if "artifact" in dl and lib["name"].startswith("org.apache.logging.log4j:"):
            # Log4j 2.0-beta9 is vulnerable to Log4Shell; use a current Log4j 2 (+ log4jshim for removed APIs).
            artifact = lib["name"].split(":")[1]
            name = f"org.apache.logging.log4j:{artifact}:{LOG4J}"
            dest = os.path.join(LIBS, maven_path(name))
            jobs.append((["https://repo1.maven.org/maven2/"], dest, None))
            classpath.append(dest)
        elif "artifact" in dl and lib["name"].startswith("com.google.guava:guava:"):
            # Guava 17 -> current (+ guavashim / agent redirects for removed APIs)
            for name in [f"com.google.guava:guava:{GUAVA}", "com.google.guava:failureaccess:1.0.2"]:
                dest = os.path.join(LIBS, maven_path(name))
                jobs.append((["https://repo1.maven.org/maven2/"], dest, None))
                classpath.append(dest)
        elif "artifact" in dl:
            a = dl["artifact"]
            dest = os.path.join(LIBS, a["path"])
            jobs.append((a["url"], dest, a["sha1"]))
            (lwjgl2 if lib["name"].startswith("org.lwjgl.lwjgl:") else classpath).append(dest)
        if "natives" in lib and "windows" in lib["natives"]:
            key = lib["natives"]["windows"].replace("${arch}", "64")
            a = dl["classifiers"][key]
            dest = os.path.join(LIBS, a["path"])
            jobs.append((a["url"], dest, a["sha1"]))
            jobs.append(("__native__", dest, None))

    client = vjson["downloads"]["client"]
    client_jar = os.path.join(RUN, "versions", MC, f"{MC}.jar")
    jobs.append((client["url"], client_jar, client["sha1"]))

    # --- forge ---
    forge_jar = os.path.join(LIBS, maven_path(f"net.minecraftforge:forge:{FORGE}:universal"))
    fetch(FORGE_URL, forge_jar)
    fjson = json.loads(zipfile.ZipFile(forge_jar).read("version.json"))
    json.dump(fjson, open(os.path.join(RUN, "forge.json"), "w"), indent=1)
    classpath.insert(0, forge_jar)
    have = {os.path.normcase(p) for p in classpath}
    for lib in fjson["libraries"]:
        name = lib["name"]
        if name.startswith("net.minecraftforge:forge:"):
            continue
        if name.split(":")[1] in SCALA_CORE:
            # 2.11.1 fails on Java 9+ (isJavaAtLeast, runtime reflection); 2.11.12 is binary compatible
            name = f"org.scala-lang:{name.split(':')[1]}:{SCALA}"
        path = maven_path(name)
        dest = os.path.join(LIBS, path)
        if os.path.normcase(dest) in have:
            continue
        bases = [lib["url"]] if "url" in lib else []
        bases += ["https://libraries.minecraft.net/", "https://repo1.maven.org/maven2/", "https://maven.minecraftforge.net/"]
        jobs.append((bases, dest, None))
        classpath.insert(1, dest)
        have.add(os.path.normcase(dest))

    # --- modern replacements for APIs removed from the JDK ---
    for name in ["org.apache.commons:commons-compress:1.27.1",  # Pack200 (removed in Java 14)
                 "commons-io:commons-io:2.16.1",
                 "org.apache.commons:commons-lang3:3.17.0",
                 # javax.annotation.* (Resource, PostConstruct, ...) left the JDK in Java 11; Mixin 0.7 needs it
                 "javax.annotation:javax.annotation-api:1.3.2"]:
        dest = os.path.join(LIBS, maven_path(name))
        jobs.append((["https://repo1.maven.org/maven2/"], dest, None))
        classpath.insert(1, dest)

    # --- LWJGL 3 (replaces LWJGL 2 through lwjgl2shim) ---
    lwjgl3 = []
    for module in ["lwjgl", "lwjgl-glfw", "lwjgl-opengl", "lwjgl-openal"]:
        for cls in ["", ":natives-windows"]:
            name = f"org.lwjgl:{module}:{LWJGL3}{cls}"
            dest = os.path.join(LIBS, maven_path(name))
            jobs.append((["https://repo1.maven.org/maven2/"], dest, None))
            lwjgl3.append(dest)

    def run_job(j):
        url, dest, sha1 = j
        if url == "__native__":
            return
        if isinstance(url, list):
            for b in url:
                try:
                    return fetch(b.rstrip("/") + "/" + maven_path_from_dest(dest), dest)
                except Exception:
                    continue
            raise RuntimeError(f"could not download {dest}")
        return fetch(url, dest, sha1)

    def maven_path_from_dest(dest):
        return os.path.relpath(dest, LIBS).replace("\\", "/")

    with ThreadPoolExecutor(8) as ex:
        list(ex.map(run_job, jobs))

    os.makedirs(NATIVES, exist_ok=True)
    for url, dest, _ in jobs:
        if url == "__native__":
            with zipfile.ZipFile(dest) as z:
                for n in z.namelist():
                    if n.endswith((".dll", ".so", ".dylib", ".jnilib")) and "/" not in n:
                        z.extract(n, NATIVES)

    # --- assets ---
    ai = vjson["assetIndex"]
    idx_path = fetch(ai["url"], os.path.join(ASSETS, "indexes", f"{ai['id']}.json"), ai["sha1"])
    objs = json.load(open(idx_path))["objects"]

    def obj(o):
        h = o["hash"]
        fetch(f"https://resources.download.minecraft.net/{h[:2]}/{h}", os.path.join(ASSETS, "objects", h[:2], h), h)

    with ThreadPoolExecutor(16) as ex:
        list(ex.map(obj, objs.values()))

    classpath.append(client_jar)
    # default: shim first so its org.lwjgl.* LWJGL 2 classes win, then LWJGL 3
    shim = os.path.join(ROOT, "build", "lwjgl2shim.jar")
    shims = [os.path.join(ROOT, "build", n) for n in ("log4jshim.jar", "guavashim.jar", "fmlplugin.jar")]
    with open(os.path.join(RUN, "classpath.txt"), "w") as f:
        f.write(os.pathsep.join([shim] + shims + lwjgl3 + classpath))
    with open(os.path.join(RUN, "classpath-lwjgl2.txt"), "w") as f:
        f.write(os.pathsep.join(shims + classpath[:-1] + lwjgl2 + classpath[-1:]))
    # compile classpath for lwjgl2shim
    with open(os.path.join(RUN, "lwjgl3-compile.txt"), "w") as f:
        f.write(os.pathsep.join(p for p in lwjgl3 if "natives" not in p))
    print("OK", len(classpath), "classpath entries;", len(objs), "assets; assetIndex", ai["id"])
    print("mainClass", fjson["mainClass"])
    print("args", fjson.get("minecraftArguments"))


if __name__ == "__main__":
    main()
