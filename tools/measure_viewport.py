#!/usr/bin/env python3
"""Measures GET /api/v1/assets latency over parallel connections and prints percentiles.

Standard library only. Example:
  OPERATOR_PASSWORD=... python3 tools/measure_viewport.py --requests 2000 --connections 8
"""
import argparse
import http.client
import json
import os
import random
import threading
import time
from urllib.parse import urlparse


def login(url, username, password):
    conn = http.client.HTTPConnection(url.hostname, url.port or 80, timeout=10)
    conn.request("POST", "/api/v1/auth/login", body=json.dumps({"username": username, "password": password}),
                 headers={"Content-Type": "application/json"})
    token = json.loads(conn.getresponse().read())["accessToken"]
    conn.close()
    return token


def random_box(rng, width, height):
    min_lon = rng.uniform(166.0, 179.0 - width)
    min_lat = rng.uniform(31.0, 42.0 - height)
    return "%.3f,%.3f,%.3f,%.3f" % (min_lon, min_lat, min_lon + width, min_lat + height)


def worker(url, token, count, seed, args, timings, matches, errors):
    rng = random.Random(seed)
    conn = http.client.HTTPConnection(url.hostname, url.port or 80, timeout=10)
    for _ in range(count):
        path = "/api/v1/assets?limit=1000&bbox=" + random_box(rng, args.width, args.height)
        started = time.perf_counter()
        conn.request("GET", path, headers={"Authorization": "Bearer " + token})
        response = conn.getresponse()
        body = response.read()
        elapsed = (time.perf_counter() - started) * 1000
        if response.status == 200:
            timings.append(elapsed)
            matches.append(len(json.loads(body)["items"]))
        else:
            errors.append(response.status)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--base-url", default="http://localhost:8080")
    ap.add_argument("--username", default="op01")
    ap.add_argument("--password", default=os.environ.get("OPERATOR_PASSWORD"))
    ap.add_argument("--requests", type=int, default=2000)
    ap.add_argument("--connections", type=int, default=8)
    ap.add_argument("--width", type=float, default=7.0, help="viewport width in degrees of longitude")
    ap.add_argument("--height", type=float, default=5.5, help="viewport height in degrees of latitude")
    args = ap.parse_args()
    url = urlparse(args.base_url)
    token = login(url, args.username, args.password)
    timings, matches, errors = [], [], []
    threads = [threading.Thread(target=worker, args=(url, token, args.requests // args.connections, seed, args,
                                                     timings, matches, errors))
               for seed in range(args.connections)]
    started = time.time()
    for thread in threads:
        thread.start()
    for thread in threads:
        thread.join()
    timings.sort()
    matches.sort()

    def percentile(values, p):
        return values[min(len(values) - 1, int(len(values) * p))]

    print(json.dumps({
        "requests": len(timings), "errors": len(errors), "seconds": round(time.time() - started, 1),
        "matchedAssets": {"min": matches[0], "median": percentile(matches, 0.5), "max": matches[-1]},
        "latencyMs": {"p50": round(percentile(timings, 0.5), 1), "p95": round(percentile(timings, 0.95), 1),
                      "p99": round(percentile(timings, 0.99), 1), "max": round(timings[-1], 1)},
    }))


if __name__ == "__main__":
    main()
