"""Apply the pre-registered sampler and default-source decision rules to JMH results.

Usage:  python3 benchmarks/analyze.py benchmarks/results/<run-dir> [<run-dir> ...]
Prints a Markdown summary per run and each rule's verdict. Reads only; changes nothing.
"""
import json
import sys
from pathlib import Path

ID_FLOOR = 1_000_000  # default-source trigger 1: IDs/s
SCALING_DROP = 0.80  # default-source trigger 1: more threads may not fall below 80% of 1 thread
DRBG_SHARE = 0.50  # default-source trigger 2: shared default at all cores vs per-thread DRBG
MASK_MARGIN = 1.10  # sampler: mask must be >= 10% faster


def load(run):
    rows = []
    for f in sorted(run.glob("*.json")):
        if f.name == "environment.json":
            continue
        for r in json.loads(f.read_text()):
            m = r["primaryMetric"]
            lo, hi = m["scoreConfidence"]
            rows.append({
                "name": r["benchmark"].rsplit(".", 2)[-2] + "." + r["benchmark"].rsplit(".", 1)[-1],
                "threads": r["threads"],
                "params": r.get("params", {}),
                "score": m["score"], "error": m["scoreError"], "lo": lo, "hi": hi, "unit": m["scoreUnit"],
            })
    return rows


def ids_per_second(r):
    if r["name"].startswith("VirtualThreadBenchmark"):
        per_op = int(r["params"]["tasks"]) * int(r["params"]["idsPerTask"])
        assert r["unit"] == "ops/s"
        return r["score"] * per_op, r["lo"] * per_op, r["hi"] * per_op
    assert r["unit"] == "ops/ms", r["unit"]
    return r["score"] * 1000, r["lo"] * 1000, r["hi"] * 1000


def find(rows, name, threads=None, **params):
    hits = [r for r in rows if r["name"] == name and (threads is None or r["threads"] == threads)
            and all(r["params"].get(k) == str(v) for k, v in params.items())]
    assert len(hits) == 1, (name, threads, params, len(hits))
    return hits[0]


def analyze(run):
    env = json.loads((run / "environment.json").read_text())
    rows = load(run)
    print(f"## {run.name}\n")
    print(f"{env['os']} · {env['cpu']} · {env['performanceCores']}P+{env['efficiencyCores']}E "
          f"({env['logicalCpus']} CPUs) · {env['memoryBytes'] / 2**30:.1f} GiB · power: {env['power']} · "
          f"container: {env['container']} · commit {env['gitCommit'][:7]} (dirty={env['gitDirty']}) · "
          f"mode {env['mode']}\n")
    print("| Benchmark | Threads | Params | IDs/s | ± 99.9% CI |\n|---|---|---|---|---|")
    for r in sorted(rows, key=lambda r: (r["name"], r["threads"], sorted(r["params"].items()))):
        s, lo, hi = ids_per_second(r)
        params = ", ".join(f"{k}={v}" for k, v in sorted(r["params"].items())) or "-"
        print(f"| {r['name']} | {r['threads']} | {params} | {s:,.0f} | {(hi - lo) / 2:,.0f} |")
    print()

    # --- sampler --------------------------------------------------------------------------
    q7_wins = []
    for size in (21, 38):
        ship = find(rows, "SamplerBenchmark.cutoffShipped", size=size)
        local = find(rows, "SamplerBenchmark.cutoffLocal", size=size)
        mask = find(rows, "SamplerBenchmark.maskLocal", size=size)
        sane = local["lo"] <= ship["hi"] and ship["lo"] <= local["hi"]
        ratio = mask["score"] / ship["score"]
        win = ratio >= MASK_MARGIN and mask["lo"] > ship["hi"]
        q7_wins.append(win and sane)
        print(f"- sampler size {size}: mask/shipped = {ratio:.3f} (needs ≥ {MASK_MARGIN} and non-overlapping CI) → "
              f"{'MASK WINS' if win else 'keep cutoff'}; copy sanity (cutoffLocal overlaps cutoffShipped): "
              f"{'ok' if sane else 'FAILED — rerun, do not judge'}")
    print(f"- **Sampler on this platform: {'mask wins at both sizes' if all(q7_wins) else 'keep cutoff-and-modulo'}**")

    # --- default source --------------------------------------------------------------------------
    shared = sorted((r for r in rows if r["name"] == "ContentionBenchmark.sharedDefault"), key=lambda r: r["threads"])
    drbg = {r["threads"]: r for r in rows if r["name"] == "ContentionBenchmark.drbgPerThread"}
    vt = find(rows, "VirtualThreadBenchmark.virtualThreads")
    one = ids_per_second(shared[0])[0]
    loads = [(f"{r['threads']} thread(s)", ids_per_second(r)[0]) for r in shared]
    loads.append(("10,000 virtual threads", ids_per_second(vt)[0]))
    floor_hit = [(n, v) for n, v in loads if v < ID_FLOOR]
    drop_hit = [(f"{r['threads']} threads", ids_per_second(r)[0]) for r in shared[1:]
                if ids_per_second(r)[0] < SCALING_DROP * one]
    all_cores = shared[-1]
    share = all_cores["score"] / drbg[all_cores["threads"]]["score"]
    trigger1 = bool(floor_hit or drop_hit)
    trigger2 = share < DRBG_SHARE
    for n, v in loads:
        print(f"- default source, load {n}: {v:,.0f} IDs/s ({v / one:.2f}× one thread)")
    print(f"- default-source trigger 1 (floor {ID_FLOOR:,} IDs/s, or > 20% drop vs 1 thread): "
          f"{'FIRES ' + str(floor_hit + drop_hit) if trigger1 else 'no'}")
    print(f"- default-source trigger 2 (shared at {all_cores['threads']} threads vs per-thread DRBG = {share:.2f}, "
          f"fires below {DRBG_SHARE}): {'FIRES' if trigger2 else 'no'}")
    print(f"- **Default source on this platform: {'BOTTLENECK — stop and bring options' if trigger1 or trigger2 else 'no bottleneck'}**\n")
    return all(q7_wins), trigger1 or trigger2


if __name__ == "__main__":
    verdicts = [analyze(Path(p)) for p in sys.argv[1:]]
    if verdicts:
        print(f"**Overall sampler:** {'switch to mask' if all(v[0] for v in verdicts) else 'keep cutoff-and-modulo'} · "
              f"**Overall default source:** {'escalate to owner' if any(v[1] for v in verdicts) else 'close (≤ 10 cores)'}")
