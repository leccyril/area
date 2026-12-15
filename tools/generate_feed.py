#!/usr/bin/env python3
"""Builds a larger feed file from the supplied one, for volume and performance runs.

The supplied feed is repeated in laps. Each lap after the first gives every report a new id and moves its
observation time forward by the lap length, so the reports are new to the system and the assets keep
moving. A line whose id or time cannot be read is copied as it is: the bad lines of the feed stay bad.
Standard library only. Example, 5 million lines split over 4 files, one per replay process:
  python3 tools/generate_feed.py --lines 5000000 --parts 4 --out /tmp/feed-5m
  FEED_PASSWORD=... python3 tools/replay.py --speed max --connections 8 --file /tmp/feed-5m-1.ndjson.gz
"""
import argparse
import gzip
import hashlib
import os
import re
import sys
from datetime import datetime, timedelta, timezone

REPORT_ID = re.compile(r'"reportId":"([^"]*)"')
OBSERVED_AT = re.compile(r'"observedAt":"(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3})Z"')
TIME_FORMAT = "%Y-%m-%dT%H:%M:%S.%f"
REPORT_ID_LENGTH = 16
MILLISECOND_DIGITS_DROPPED = 3
PROGRESS_EVERY_LINES = 500000
PLAUSIBLE_SPREAD = timedelta(days=1)


def read_source(path):
    with gzip.open(path, "rt", encoding="utf-8", newline="\n") as source:
        return [line.rstrip("\n") for line in source if line.strip()]


def observed_times(lines):
    for line in lines:
        match = OBSERVED_AT.search(line)
        if match:
            yield datetime.strptime(match.group(1), TIME_FORMAT)


def lap_length(lines, gap_seconds):
    times = sorted(observed_times(lines))
    if not times:
        sys.exit("no readable observedAt in the source file")
    # The feed carries a few deliberately absurd times (years away); they must not stretch the lap.
    median = times[len(times) // 2]
    plausible = [time for time in times if abs(time - median) <= PLAUSIBLE_SPREAD]
    return plausible[-1] - plausible[0] + timedelta(seconds=gap_seconds), plausible[-1]


def shifted(line, lap, shift):
    if lap == 0:
        return line

    def new_id(match):
        digest = hashlib.sha256(("%s#%d" % (match.group(1), lap)).encode("utf-8")).hexdigest()
        return '"reportId":"%s"' % digest[:REPORT_ID_LENGTH]

    def new_time(match):
        moved = datetime.strptime(match.group(1), TIME_FORMAT) + shift * lap
        return '"observedAt":"%sZ"' % moved.strftime(TIME_FORMAT)[:-MILLISECOND_DIGITS_DROPPED]

    return OBSERVED_AT.sub(new_time, REPORT_ID.sub(new_id, line, count=1), count=1)


def generated(lines, total, shift):
    for index in range(total):
        yield shifted(lines[index % len(lines)], index // len(lines), shift)


def write_parts(lines, args, shift):
    per_part = -(-args.lines // args.parts)
    stream = generated(lines, args.lines, shift)
    written = 0
    for part in range(1, args.parts + 1):
        path = "%s-%d.ndjson.gz" % (args.out, part)
        with gzip.open(path, "wt", encoding="utf-8", newline="\n", compresslevel=args.compression) as target:
            for _ in range(min(per_part, args.lines - written)):
                target.write(next(stream) + "\n")
                written += 1
                if written % PROGRESS_EVERY_LINES == 0:
                    print("  %d lines written" % written)
        print("%s (%d bytes)" % (path, os.path.getsize(path)))


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--source", default=os.path.join(here, "feed.ndjson.gz"))
    ap.add_argument("--lines", type=int, required=True, help="lines to write in total")
    ap.add_argument("--parts", type=int, default=1, help="files to write, one per replay process")
    ap.add_argument("--out", required=True, help="path prefix; files are <out>-1.ndjson.gz, <out>-2.ndjson.gz ...")
    ap.add_argument("--gap-seconds", type=float, default=1.0, help="pause between two laps, in feed time")
    ap.add_argument("--compression", type=int, default=3, help="gzip level, 1 (fast) to 9 (small)")
    args = ap.parse_args()
    if args.lines < 1 or args.parts < 1:
        sys.exit("--lines and --parts must be at least 1")

    lines = read_source(args.source)
    shift, newest = lap_length(lines, args.gap_seconds)
    laps = -(-args.lines // len(lines))
    last = newest + shift * (laps - 1)
    if last.replace(tzinfo=timezone.utc) > datetime.now(timezone.utc):
        sys.exit("%d laps would end at %sZ, in the future: the API rejects such reports" % (laps, last.isoformat()))
    print("%d source lines, %d laps of %s, last report at %sZ" % (len(lines), laps, shift, last.isoformat()))
    write_parts(lines, args, shift)


if __name__ == "__main__":
    main()
