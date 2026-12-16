"""Compare the traces of the original and the patched class.

Views must be identical (as multisets while sorting is paused in mode B, where the paused order depends on
which views were drawn). The selected slot must be identical, except after the original has silently moved
the selection to another kind (it reports that itself as a VIOLATION), until the user selects again.
"""
import sys, collections
mode, lo, hi, d = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
RESYNC = ("select slot", "deselect", "channel", "quantity 0")
SELECTION_ONLY = ("select slot", "select nothing", "server selects")
tot = collections.Counter(); examples = []; stale_examples = []
for seed in range(lo, hi + 1):
    def load(v):
        steps, viol = {}, {}
        for line in open(f"{d}/{v}/{mode}-{seed}.txt", encoding="utf-8"):
            line = line.rstrip("\n")
            if line.startswith("VIOLATION step "):
                n = int(line.split()[2].rstrip(":")); viol.setdefault(n, []).append(line); continue
            if line.startswith("NOTE") or line.startswith("observations"): continue
            parts = line.split(" | ")
            steps[int(parts[0])] = parts
        return steps, viol
    (o, ov), (p, pv) = load("orig"), load("patched")
    assert o.keys() == p.keys(), f"seed {seed}: different steps"
    for n, v in pv.items():
        same = n in ov and o[n] == p[n]
        tot["patched fails the rig's selection check, identically to the original" if same
            else "patched violations"] += len(v)
        if not same: examples.append((seed, n, "patched violation", o[n], p[n]))
    diverged = False
    order_diverged = False
    for n in sorted(o):
        a, b = o[n], p[n]
        tot["steps"] += 1
        if a[1] != b[1]:
            if a[1].startswith(SELECTION_ONLY) and b[1].startswith(SELECTION_ONLY) and (order_diverged or mode == "B"):
                # Which slot or kind gets selected depends on the order of the list, which differed
                tot["a different slot was picked because the order differed (expected)"] += 1
                order_diverged = True
            else:
                tot["REAL: different action"] += 1; examples.append((seed, n, "action", a, b)); break
        if len(a) == 3 or len(b) == 3:
            if len(a) != len(b): tot["REAL: observed differs"] += 1; examples.append((seed, n, "observed", a, b))
            continue
        tot["observations"] += 1
        paused = a[3] == "paused true"
        va, vb = (a[5] if len(a) > 5 else ""), (b[5] if len(b) > 5 else "")
        same_view = sorted(va.split()) == sorted(vb.split())
        if same_view and va != vb:
            tot["paused order differs, same content (expected)" if paused
                else "unsorted order differs, same content (original shows a stale order)"] += 1
            if not paused: stale_examples.append((seed, n, a[1][:40]))
        if not same_view:
            tot["REAL: view differs"] += 1; examples.append((seed, n, "view", a, b))
        if mode == "B":
            continue
        resync = a[1].startswith(RESYNC) and not a[1].endswith("nothing")
        if va != vb:
            order_diverged = True
        elif resync:
            order_diverged = False
        if resync:
            diverged = False
        if order_diverged:
            if a[4] != b[4]: tot["selection differs while the paused order differs (expected)"] += 1
            continue
        if a[4] != b[4]:
            if diverged:
                tot["selection differs after an original bug (expected)"] += 1
            elif n in ov and n not in pv:
                tot["original moved the selection to another kind (original bug)"] += 1; diverged = True
            else:
                def sel(x):
                    slot, qty = x[4].replace("active ", "").split(" x"); return int(slot), int(qty)
                (sa, qa), (sb, qb) = sel(a), sel(b)
                shown = vb.split()
                slotqty = int(shown[sb].split("/")[0].split("x")[1]) if 0 <= sb < len(shown) else None
                if mode == "P" and sa == sb and slotqty is not None and qb == min(qa, slotqty):
                    tot["patched limits the quantity to what the slot holds (expected with clicks pending)"] += 1
                else:
                    tot["REAL: selection differs"] += 1; examples.append((seed, n, "selection", a, b))
                diverged = True
for k, v in sorted(tot.items()): print(f"{v:8d}  {k}")
for seed, n, kind, a, b in examples[:6]:
    print(f"--- seed {seed} step {n} {kind}\n  orig   : {' | '.join(a)[:260]}\n  patched: {' | '.join(b)[:260]}")
print("stale-order examples (seed, step, action):", stale_examples[:8])
