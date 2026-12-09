#!/usr/bin/env python3
"""Per-area benchmark statistics from self-test reports: mean, median, p95, p99 of RealTerra ms/chunk.

usage: tools/bench_stats.py BASE_REPORT NEW_REPORT [...pairs]
Prints both and the change; the A9 perf gate is a p95 regression under 25%. Percentiles are over benchmark
areas (each 7x7 chunks), not single chunks: the headless benchmark times whole areas.
"""
import re, statistics, sys


def stats(path):
    t = open(path).read()
    a = sorted(float(x) for x in re.findall(r'RealTerra ([\d.]+) ms/chunk, vanilla [\d.]+ ms/chunk, ratio [\d.]+\n', t))
    pct = lambda q: a[min(len(a) - 1, int(round(q * (len(a) - 1))))]
    return {'n': len(a), 'mean': sum(a) / len(a), 'median': statistics.median(a), 'p95': pct(0.95), 'p99': pct(0.99)}


args = sys.argv[1:]
fail = False
for base, new in zip(args[::2], args[1::2]):
    b, n = stats(base), stats(new)
    print(f'{new}  ({n["n"]} areas)')
    for k in ('mean', 'median', 'p95', 'p99'):
        print(f'  {k:6s} {b[k]:7.1f} -> {n[k]:7.1f} ms/chunk  {100 * (n[k] / b[k] - 1):+6.1f}%')
    if n['p95'] > 1.25 * b['p95']: fail = True
print('perf gate (p95 regression < 25%):', 'FAIL' if fail else 'PASS')
sys.exit(1 if fail else 0)
