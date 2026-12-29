#!/bin/bash
# قياس حقيقي قبل/بعد: تثبيت Ubuntu+Hermes مرة واحدة بنسخة "قبل"،
# قياس إقلاع Gateway البارد 3 مرات، ثم تثبيت "بعد" فوقها (البيانات
# محفوظة) وقياس 3 مرات بنفس الطريقة. النتائج في boot-results.txt.
set +e
PKG=com.hermes.android
mkdir -p shots
RESULTS=boot-results.txt
: > "$RESULTS"
log() { echo "$*" | tee -a "$RESULTS"; }

health_ok() { curl -sf --max-time 2 http://127.0.0.1:8642/health >/dev/null 2>&1; }

measure() {
  local label="$1"
  for run in $(seq 1 "${2:-4}"); do
    adb shell am force-stop $PKG
    sleep 3
    local down=0
    for _ in $(seq 1 20); do health_ok || { down=1; break; }; sleep 1; done
    [ "$down" = 1 ] || log "$label run$run WARNING: gateway still healthy after force-stop"
    adb forward tcp:8642 tcp:8642 >/dev/null 2>&1
    adb logcat -c
    local t0 t1 elapsed total
    t0=$(date +%s.%N)
    total=$(adb shell am start -W -n $PKG/.MainActivity 2>/dev/null | grep -i TotalTime)
    # Peak guest-process sampler outside the health loop (its adb
    # round-trips must not inflate gateway_health_s).
    local peakfile="/tmp/hermes_peak_$$"
    echo 0 > "$peakfile"
    ( while [ ! -f "${peakfile}.stop" ]; do
        n=$(adb shell ps -A 2>/dev/null | grep -vi 'com\.hermes\.android' | grep -ciE 'proot|python|hermes')
        cur=$(cat "$peakfile" 2>/dev/null || echo 0)
        [ "$n" -gt "$cur" ] && echo "$n" > "$peakfile"
        sleep 0.5
      done ) &
    local sampler=$!
    local ok=0
    for i in $(seq 1 600); do
      if health_ok; then ok=1; break; fi
      sleep 0.5
    done
    t1=$(date +%s.%N)
    touch "${peakfile}.stop"
    wait "$sampler" 2>/dev/null
    local maxproc
    maxproc=$(cat "$peakfile" 2>/dev/null || echo 0)
    rm -f "$peakfile" "${peakfile}.stop"
    elapsed=$(python3 -c "print(f'{$t1-$t0:.1f}')")
    local bootms=""
    for _ in $(seq 1 10); do
      bootms=$(adb logcat -d 2>/dev/null | grep -o 'HERMES_BOOT_MS=[0-9]*' | tail -1)
      [ -n "$bootms" ] && break
      sleep 0.5
    done
    log "$label run$run gateway_health_s=$elapsed ok=$ok max_guest_procs=$maxproc $total $bootms"
    adb logcat -d 2>/dev/null | grep "BOOT_STAGE" | tail -6 | while read -r l; do log "$label run$run stage $l"; done
    sleep 25
  done
}

log "=== install BEFORE apk, first launch (Ubuntu+Hermes auto-install) ==="
adb install -r before.apk || { log "BEFORE INSTALL FAILED"; exit 1; }
adb shell am start -n $PKG/.MainActivity
adb forward tcp:8642 tcp:8642
sleep 20
INSTALLED=0
for i in $(seq 1 30); do
  if adb shell run-as $PKG ls files/ubuntu-rootfs/.hermes-installed >/dev/null 2>&1; then
    log "INSTALL COMPLETE at minute $i"; INSTALLED=1; break
  fi
  if ! adb shell pidof $PKG >/dev/null 2>&1; then
    sleep 10
    adb shell pidof $PKG >/dev/null 2>&1 || {
      log "app process gone, relaunching once"
      adb shell am start -n $PKG/.MainActivity; sleep 20
      adb shell pidof $PKG >/dev/null 2>&1 || { log "APP DIED DURING INSTALL"; break; }
    }
  fi
  sleep 60
done
[ "$INSTALLED" = "1" ] || { adb logcat -d > shots/boot-logcat.txt; log "INSTALL FAILED"; exit 1; }
for i in $(seq 1 36); do health_ok && break; sleep 10; done
health_ok && log "initial health OK" || log "initial health NOT OK"
sleep 30

log "=== ABAB measurements (alternating installs, data preserved, n=5 pairs) ==="
for pair in 1 2 3 4 5; do
  adb shell am force-stop $PKG; sleep 3
  adb install -r -d before.apk >/dev/null 2>&1 || log "pair$pair BEFORE reinstall failed"
  measure BEFORE 1
  adb shell am force-stop $PKG; sleep 3
  adb install -r -d after.apk >/dev/null 2>&1 || log "pair$pair AFTER reinstall failed"
  measure AFTER 1
done
python3 - <<'PYEOF' >> "$RESULTS" 2>/dev/null || true
import re, statistics
vals={"BEFORE":[],"AFTER":[]}
for line in open("boot-results.txt"):
    m=re.match(r"(BEFORE|AFTER) run\d+ gateway_health_s=([0-9.]+) ok=1",line)
    if m: vals[m.group(1)].append(float(m.group(2)))
for k,v in vals.items():
    if v: print(f"SUMMARY {k} n={len(v)} median={statistics.median(v):.1f} min={min(v):.1f} max={max(v):.1f} values={v}")
PYEOF

log "=== links screenshots (part2 capture on AFTER) ==="
cp after.apk app-scaffold/app/build/outputs/apk/debug/app-debug.apk 2>/dev/null || {
  mkdir -p app-scaffold/app/build/outputs/apk/debug
  cp after.apk app-scaffold/app/build/outputs/apk/debug/app-debug.apk
}
HERMES_SHOT_PART=2 bash capture-screenshots.sh 2>&1 | tail -20
log "capture exit=$?"
adb shell run-as $PKG cat files/ubuntu-rootfs/root/.hermes/logs/supervisor.log \
  > shots/supervisor.log 2>/dev/null || true
tail -40 shots/supervisor.log >> "$RESULTS" 2>/dev/null || true
log "=== BOOT_STAGE lines (supervisor) ==="
grep "BOOT_STAGE" shots/supervisor.log >> "$RESULTS" 2>/dev/null || true
log "=== BOOT_STAGE lines (logcat) ==="
adb logcat -d 2>/dev/null | grep -E "BOOT_STAGE|HERMES_BOOT_MS" | tail -40 >> "$RESULTS" || true
adb logcat -d > shots/boot-logcat.txt
log "DONE"
cat "$RESULTS"
