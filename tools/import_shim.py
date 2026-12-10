"""Import the LWJGL2-on-LWJGL3 shim sources from third_party/legacy-lwjgl3 (Zarzelcow, LGPL-2.1;
LWJGL 2 parts BSD) into lwjgl2shim/src, adapted for Forge/LaunchWrapper:
 - package com.github.zarzelcow.legacylwjgl3 -> org.lwjgl.legacy (LaunchClassLoader leaves org.lwjgl.* to its parent)
 - drop Fabric/Kotlin/mixin glue (we patch LWJGL 3 classes from our Java agent instead)
Files we rewrote ourselves live directly in lwjgl2shim/src and are not overwritten.
"""
import os, re, shutil, glob

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = glob.glob(os.path.join(ROOT, "third_party", "legacy-lwjgl3-*", "src", "main", "java"))[0]
DST = os.path.join(ROOT, "lwjgl2shim", "src")
OWN = {"org/lwjgl/LWJGLUtil.java", "org/lwjgl/opengl/PixelFormat.java","org/lwjgl/opengl/GLContext.java", "org/lwjgl/legacy/ALExtensions.java",
       # modified here (high polling-rate mouse fix): keep our versions
       "org/lwjgl/opengl/EventQueue.java", "org/lwjgl/legacy/implementation/glfw/GLFWMouseImplementation.java"}
SKIP = re.compile(r"(EarlyRiser|LegacyLWJGL3\.java|/mixin/|\.kt$)")

n = 0
for path in glob.glob(os.path.join(SRC, "**", "*.java"), recursive=True):
    rel = os.path.relpath(path, SRC).replace("\\", "/")
    if SKIP.search(rel):
        continue
    rel = rel.replace("com/github/zarzelcow/legacylwjgl3", "org/lwjgl/legacy")
    if rel in OWN:
        continue
    text = open(path, encoding="utf-8").read().replace("com.github.zarzelcow.legacylwjgl3", "org.lwjgl.legacy")
    out = os.path.join(DST, rel)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    open(out, "w", encoding="utf-8").write(text)
    n += 1
print("imported", n, "files")
