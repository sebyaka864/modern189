"""Write Log4j's plugin index (Log4j2Plugins.dat) for Mojang's Queue appender into a directory.

Mojang's appender (com.mojang.util.QueueLogAppender, in authlib) predates Log4j's plugin index, so configurations
found it by scanning its package, which Log4j 2.24 warns about at every start. With this index in log4jshim.jar the
modern189 Forge configuration names no package. Format: Log4j's PluginCache.writeCache (java.io.DataOutputStream).
"""
import os
import struct
import sys

PLUGINS = {"core": [("queue", "com.mojang.util.QueueLogAppender", "Queue", True, False)]}


def utf(text):
    data = text.encode("utf-8")
    return struct.pack(">H", len(data)) + data


def main(out_dir):
    data = struct.pack(">i", len(PLUGINS))
    for category, entries in PLUGINS.items():
        data += utf(category) + struct.pack(">i", len(entries))
        for key, class_name, name, printable, defer in entries:
            data += utf(key) + utf(class_name) + utf(name) + struct.pack(">??", printable, defer)
    path = os.path.join(out_dir, "META-INF", "org", "apache", "logging", "log4j", "core", "config", "plugins")
    os.makedirs(path, exist_ok=True)
    with open(os.path.join(path, "Log4j2Plugins.dat"), "wb") as f:
        f.write(data)


if __name__ == "__main__":
    main(sys.argv[1])
