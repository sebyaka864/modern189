"""List which classes in the given jars reference a package prefix (e.g. org/apache/logging/log4j/core).
Usage: python tools/scan_refs.py <prefix> <jar>...   Prints referencing class -> referenced names."""
import sys, zipfile, struct

def cp_strings(data):
    count = struct.unpack(">H", data[8:10])[0]
    i, idx, out = 10, 1, []
    while idx < count:
        tag = data[i]
        if tag == 1:
            ln = struct.unpack(">H", data[i+1:i+3])[0]
            out.append(data[i+3:i+3+ln].decode("utf-8", "replace"))
            i += 3 + ln
        elif tag in (7, 8, 16, 19, 20): i += 3
        elif tag == 15: i += 4
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18): i += 5
        elif tag in (5, 6): i += 9; idx += 1
        else: break
        idx += 1
    return out

prefix = sys.argv[1]
for jar in sys.argv[2:]:
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            if not n.endswith(".class") or n.startswith(prefix):
                continue
            hits = sorted({s for s in cp_strings(z.read(n)) if prefix in s})
            if hits:
                print(n, "->", "; ".join(h[:120] for h in hits))
