"""Which members of a library do consumer jars use that a newer library version no longer has?
Usage: python tools/api_diff.py <package-prefix> --consumers a.jar b.jar --library new1.jar [new2.jar]
Looks up each referenced class/method/field in the new library, walking superclasses/interfaces."""
import sys, zipfile, struct, argparse
from collections import defaultdict

OBJECT_METHODS = {"equals", "hashCode", "toString", "getClass", "notify", "notifyAll", "wait", "clone", "finalize", "<init>"}


def parse(data):
    """Return (this, super, interfaces, members{name+desc}, refs[(kind, owner, name, desc)])."""
    count = struct.unpack(">H", data[8:10])[0]
    cp = [None] * count
    i, idx = 10, 1
    while idx < count:
        tag = data[i]
        if tag == 1:
            ln = struct.unpack(">H", data[i+1:i+3])[0]
            cp[idx] = (1, data[i+3:i+3+ln].decode("utf-8", "replace")); i += 3 + ln
        elif tag in (7, 8, 16, 19, 20):
            cp[idx] = (tag, struct.unpack(">H", data[i+1:i+3])[0]); i += 3
        elif tag == 15:
            i += 4
        elif tag in (9, 10, 11, 12):
            cp[idx] = (tag,) + struct.unpack(">HH", data[i+1:i+5]); i += 5
        elif tag in (3, 4, 17, 18):
            i += 5
        elif tag in (5, 6):
            i += 9; idx += 1
        idx += 1
    utf = lambda k: cp[k][1]
    cls = lambda k: utf(cp[k][1])
    acc, this, sup, n_if = struct.unpack(">HHHH", data[i:i+8]); i += 8
    ifaces = [cls(struct.unpack(">H", data[i+2*j:i+2*j+2])[0]) for j in range(n_if)]; i += 2 * n_if
    members = set()
    for _ in range(2):  # fields, methods
        n = struct.unpack(">H", data[i:i+2])[0]; i += 2
        for _ in range(n):
            _, ni, di, ac = struct.unpack(">HHHH", data[i:i+8]); i += 8
            members.add(utf(ni) + utf(di))
            for _ in range(ac):
                ln = struct.unpack(">I", data[i+2:i+6])[0]; i += 6 + ln
    refs = []
    for e in cp:
        if e and e[0] in (9, 10, 11):
            nat = cp[e[2]]
            refs.append(("field" if e[0] == 9 else "method", cls(e[1]), utf(nat[1]), utf(nat[2])))
        elif e and e[0] == 7:
            refs.append(("class", utf(e[1]), "", ""))
    return cls(this), (cls(sup) if sup else None), ifaces, members, refs


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("prefix")
    ap.add_argument("--consumers", nargs="+", required=True)
    ap.add_argument("--library", nargs="+", required=True)
    a = ap.parse_args()

    lib = {}
    for jar in a.library:
        with zipfile.ZipFile(jar) as z:
            for n in z.namelist():
                if n.endswith(".class") and not n.startswith("META-INF/") and "module-info" not in n:
                    t, s, ifs, mem, _ = parse(z.read(n))
                    lib[t] = (s, ifs, mem)

    def has(owner, member, seen=None):
        seen = seen or set()
        if owner == "java/lang/Object":
            return member.split("(")[0] in OBJECT_METHODS
        if owner in seen or owner not in lib:
            # other JDK supertypes (AbstractList, ...): assume their methods exist; library fields never live there
            return owner.startswith("java/") and "(" in member
        seen.add(owner)
        s, ifs, mem = lib[owner]
        if member in mem:
            return True
        return any(has(x, member, seen) for x in ([s] if s else []) + ifs)

    missing = defaultdict(set)
    for jar in a.consumers:
        with zipfile.ZipFile(jar) as z:
            for n in z.namelist():
                if not n.endswith(".class"):
                    continue
                try:
                    _, _, _, _, refs = parse(z.read(n))
                except Exception:
                    continue
                for kind, owner, name, desc in refs:
                    if not owner.startswith(a.prefix):
                        continue
                    if owner.startswith("["):
                        continue
                    if owner not in lib:
                        missing[f"class {owner}"].add(n)
                    elif kind != "class" and not has(owner, name + desc):
                        missing[f"{kind} {owner}.{name}{desc}"].add(n)
    for k in sorted(missing):
        users = sorted(missing[k])
        print(f"{k}   <- {len(users)} class(es), e.g. {users[0]}")
    print(f"TOTAL missing: {len(missing)}")


if __name__ == "__main__":
    main()
