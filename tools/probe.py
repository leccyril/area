#!/usr/bin/env python3
"""Sends steady read and write traffic and counts every failed request.

Used to check that a rolling upgrade loses no request. Standard library only. Stop with Ctrl-C or --seconds.
  FEED_PASSWORD=... OPERATOR_PASSWORD=... python3 tools/probe.py --seconds 120
"""
import argparse
import http.client
import json
import os
import threading
import time
import uuid
from urllib.parse import urlparse


def login(url, username, password):
    conn = http.client.HTTPConnection(url.hostname, url.port or 80, timeout=10)
    conn.request("POST", "/api/v1/auth/login", body=json.dumps({"username": username, "password": password}),
                 headers={"Content-Type": "application/json"})
    token = json.loads(conn.getresponse().read())["accessToken"]
    conn.close()
    return token


def loop(url, make_request, deadline, totals, lock):
    conn = None
    while time.time() < deadline:
        method, path, body, headers = make_request()
        try:
            if conn is None:
                conn = http.client.HTTPConnection(url.hostname, url.port or 80, timeout=10)
            conn.request(method, path, body=body, headers=headers)
            response = conn.getresponse()
            response.read()
            ok = response.status == 200
            detail = "HTTP %d on %s" % (response.status, path.split("?")[0])
        except (OSError, http.client.HTTPException) as exc:
            ok, detail, conn = False, repr(exc), None
        with lock:
            totals["requests"] += 1
            if not ok:
                totals["failed"] += 1
                totals["failures"][detail] = totals["failures"].get(detail, 0) + 1
        time.sleep(0.01)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--base-url", default="http://localhost:8080")
    ap.add_argument("--seconds", type=float, default=60)
    args = ap.parse_args()
    url = urlparse(args.base_url)
    feed = {"Authorization": "Bearer " + login(url, "feed", os.environ["FEED_PASSWORD"]),
            "Content-Type": "application/x-ndjson"}
    operator = {"Authorization": "Bearer " + login(url, "op01", os.environ["OPERATOR_PASSWORD"])}
    run = uuid.uuid4().hex[:8]
    counter = iter(range(10 ** 9))

    def write():
        n = next(counter)
        line = json.dumps({"reportId": "probe-%s-%d" % (run, n), "assetId": "PROBE-%03d" % (n % 50),
                           "observedAt": time.strftime("%Y-%m-%dT%H:%M:%S.000Z", time.gmtime()),
                           "lat": 10.0, "lon": 100.0 + (n % 100) / 100.0, "source": "GND-9"})
        return "POST", "/api/v1/reports/batch", line + "\n", feed

    def viewport():
        return "GET", "/api/v1/assets?bbox=166,31,180,42", None, operator

    def track():
        return "GET", "/api/v1/assets/PROBE-001/track", None, operator

    totals = {"requests": 0, "failed": 0, "failures": {}}
    lock = threading.Lock()
    for make in (write, write):
        loop(url, make, time.time() + 0.001, totals, lock)
    deadline = time.time() + args.seconds
    threads = [threading.Thread(target=loop, args=(url, make, deadline, totals, lock))
               for make in (write, write, viewport, track)]
    for thread in threads:
        thread.start()
    try:
        for thread in threads:
            thread.join()
    except KeyboardInterrupt:
        pass
    print(json.dumps(totals))


if __name__ == "__main__":
    main()
