#!/usr/bin/env python3
"""Parse `dumpsys gfxinfo <pkg> framestats` CSV from stdin; print frame p50/p95/p99.

Usage in emulator capture:
  adb shell dumpsys gfxinfo com.hermes.android framestats | python3 measure-streaming.py
Frame duration = FrameCompleted - IntendedVsync (ns -> ms).
"""
import sys, statistics

rows = []
header = None
for line in sys.stdin:
    line = line.strip()
    if line.startswith("Flags,"):
        header = [c.strip() for c in line.split(",")]
        continue
    if header and line and line[0].isdigit():
        parts = line.split(",")
        if len(parts) < len(header):
            continue
        d = dict(zip(header, parts))
        try:
            dur = (int(d["FrameCompleted"]) - int(d["IntendedVsync"])) / 1e6
        except Exception:
            continue
        if 0 < dur < 1000:
            rows.append(dur)

if not rows:
    print("STREAM_FRAMES n=0 (no framestats; measurement invalid)")
    sys.exit(0)
rows.sort()
def pct(p):
    return rows[min(len(rows) - 1, int(len(rows) * p))]
print(f"STREAM_FRAMES n={len(rows)} p50={pct(0.50):.1f}ms p95={pct(0.95):.1f}ms "
      f"p99={pct(0.99):.1f}ms max={rows[-1]:.1f}ms jank>16.7ms="
      f"{sum(1 for r in rows if r > 16.7)}")
