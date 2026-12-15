"""Measure /predict latency (RNF03: p95 < 2 s). Standard library only.

Usage: python scripts/measure_latency.py [BASE_URL] [-n 200]
"""
import argparse
import json
import statistics
import time
import urllib.request

BODY = {"sex": "female", "age": 21, "semester": 5, "health_sciences": True,
        "lives_with": "family", "works": False, "income_reduction": False,
        "perceived_ses": 3, "pss4": 8, "sleep_hours": 7.0, "sleep_quality": 3,
        "social_support": 15}


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("base_url", nargs="?", default="http://localhost:8000")
    p.add_argument("-n", type=int, default=200)
    a = p.parse_args()
    data = json.dumps(BODY).encode()
    times = []
    for _ in range(a.n):
        req = urllib.request.Request(a.base_url.rstrip("/") + "/predict", data=data,
                                     headers={"Content-Type": "application/json"})
        t0 = time.perf_counter()
        with urllib.request.urlopen(req, timeout=10) as r:
            r.read()
        times.append((time.perf_counter() - t0) * 1000)
    times.sort()
    p95 = times[min(len(times) - 1, int(round(0.95 * len(times))) - 1)]
    print(f"n={len(times)} p50={statistics.median(times):.1f} ms p95={p95:.1f} ms max={times[-1]:.1f} ms")
    print("RNF03 (p95 < 2000 ms):", "OK" if p95 < 2000 else "FAIL")


if __name__ == "__main__":
    main()
