"""Write update.json, read by Forge's version checker (the Mods screen shows "Update Available").

Every "## <version>" heading of CHANGELOG.md becomes an entry; the newest one is promoted.
"""
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RELEASES = "https://github.com/sebyaka864/modern189/releases"

with open(os.path.join(ROOT, "CHANGELOG.md"), encoding="utf-8") as f:
    versions = re.findall(r"^## (\S+)", f.read(), re.MULTILINE)
with open(os.path.join(ROOT, "VERSION"), encoding="utf-8") as f:
    current = f.read().strip()
if not versions or versions[0] != current:
    raise SystemExit("CHANGELOG.md has no section for %s at the top" % current)

data = {
    "homepage": RELEASES,
    "1.8.9": {v: "%s/tag/v%s" % (RELEASES, v) for v in versions},
    "promos": {"1.8.9-latest": current, "1.8.9-recommended": current},
}
with open(os.path.join(ROOT, "update.json"), "w", encoding="utf-8", newline="\n") as f:
    json.dump(data, f, indent=2)
    f.write("\n")
print("wrote update.json for", current)
