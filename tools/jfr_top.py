"""Summarize a JFR execution-sample export: python tools/jfr_top.py samples.json [seconds-from-start]
(make the export with: jfr print --json --events jdk.ExecutionSample rec.jfr > samples.json)
Prints the hottest methods (self time) and the hottest methods counted anywhere on the stack (inclusive)."""
import json, sys
from collections import Counter
from datetime import datetime

data = json.load(open(sys.argv[1], encoding="utf-8-sig"))
events = data["recording"]["events"]
limit = float(sys.argv[2]) if len(sys.argv) > 2 else None


def ts(e):
    return datetime.fromisoformat(e["values"]["startTime"].replace("Z", "+00:00")).timestamp()


t0 = min(ts(e) for e in events)
self_c, incl_c, pkg_c, thread_c = Counter(), Counter(), Counter(), Counter()
n = 0
for e in events:
    if limit is not None and ts(e) - t0 > limit:
        continue
    frames = (e["values"].get("stackTrace") or {}).get("frames") or []
    if not frames:
        continue
    n += 1
    thread_c[(e["values"].get("sampledThread") or {}).get("javaName")] += 1
    names = []
    for f in frames:
        m = f["method"]
        names.append(m["type"]["name"] + "." + m["name"])
    self_c[names[0]] += 1
    for name in set(names):
        incl_c[name] += 1
    pkgs = {nm.rsplit(".", 2)[0] for nm in names}
    for p in pkgs:
        pkg_c[p] += 1

print(f"samples: {n}" + (f" (first {limit}s)" if limit else ""))
print("\n-- threads"); [print(f"{c:5d}  {k}") for k, c in thread_c.most_common(8)]
print("\n-- self"); [print(f"{c:5d}  {k}") for k, c in self_c.most_common(25)]
print("\n-- inclusive (non-JDK)")
shown = 0
for k, c in incl_c.most_common():
    if k.startswith(("java.", "jdk.", "sun.")):
        continue
    print(f"{c:5d}  {k}")
    shown += 1
    if shown >= 30:
        break
