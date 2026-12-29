#!/bin/bash
# v25 loaded-history verification:
# 1) install v24 and run it long enough to create real app history/cache;
# 2) upgrade in place to v25 (adb install -r preserves app data);
# 3) run v25 and require lanes/busy/usableReady/forceEnqueued evidence.
set -u
set -o pipefail

PKG=com.muse.visitor
mkdir -p shots

fail() {
  echo "VERIFY_FAIL: $*"
  adb exec-out screencap -p > emulator-screenshot.png 2>/dev/null || true
  adb logcat -d > emulator-logcat.txt 2>/dev/null || true
  grep -iE "FATAL EXCEPTION|AndroidRuntime" emulator-logcat.txt | tail -50 || true
  exit 1
}

[ -f visitor-v24.apk.b64 ] || fail "visitor-v24.apk.b64 missing"
[ -f visitor-v25.apk.b64 ] || fail "visitor-v25.apk.b64 missing"
base64 -d visitor-v24.apk.b64 > /tmp/visitor-v24.apk || fail "cannot decode v24"
base64 -d visitor-v25.apk.b64 > /tmp/visitor-v25.apk || fail "cannot decode v25"
echo "APK_MD5 v24=$(md5sum /tmp/visitor-v24.apk | awk '{print $1}') v25=$(md5sum /tmp/visitor-v25.apk | awk '{print $1}')"

dump_ui() {
  local out="$1"
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  timeout 25 adb pull /sdcard/ui.xml "$out" >/dev/null 2>&1 || true
  [ -s "$out" ] || echo '<hierarchy/>' > "$out"
}

print_ui() {
  local file="$1"
  python3 - "$file" <<'PY'
import re, sys
x = open(sys.argv[1], encoding='utf-8', errors='ignore').read()
keys = ('Visitor v', 'Status:', 'lanes', 'المسارات', 'تشخيص', 'مراحل',
        'جاهز', 'طابور', 'قسري', 'forceEnqueued', 'Sent', 'Loaded',
        'استُخدم', 'الحية', 'كتلة', 'دول الزيارات', 'دول الكتلة', 'stack-', 'ptp-', 'smart-')
for t in re.findall(r'text="([^"]+)"', x):
    if any(k in t for k in keys):
        print(t)
PY
}

tap_start() {
  local phase="$1" i
  adb shell am start -n "$PKG/.Main" >/dev/null || fail "cannot start Main in $phase"
  sleep 5
  for i in 1 2 3 4 5 6; do
    dump_ui /tmp/ui-start.xml
    if grep -q 'text="Start"' /tmp/ui-start.xml; then
      python3 - <<'PY' || exit 1
import re, subprocess, sys
x = open('/tmp/ui-start.xml', encoding='utf-8', errors='ignore').read()
m = re.search(r'text="Start"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)
print('START_BOUNDS', m.groups() if m else None)
if not m:
    sys.exit(1)
a, b, c, d = map(int, m.groups())
subprocess.run(['adb', 'shell', 'input', 'tap', str((a+c)//2), str((b+d)//2)], check=False)
PY
      echo "START_TAPPED phase=$phase attempt=$i"
      return 0
    fi
    adb shell input swipe 500 1800 500 600 300 >/dev/null 2>&1 || true
    sleep 1
  done
  print_ui /tmp/ui-start.xml || true
  fail "Start button not found in $phase"
}

observe() {
  local phase="$1" seconds="$2" step=30 elapsed=0 n=0
  while [ "$elapsed" -lt "$seconds" ]; do
    sleep "$step"
    elapsed=$((elapsed + step)); n=$((n + 1))
    dump_ui "/tmp/ui-${phase}-${elapsed}.xml"
    cp "/tmp/ui-${phase}-${elapsed}.xml" "shots/ui-${phase}-${elapsed}.xml" 2>/dev/null || true
    echo "=== phase=$phase t=${elapsed}s ==="
    print_ui "/tmp/ui-${phase}-${elapsed}.xml"
    if adb shell pidof "$PKG" >/dev/null 2>&1; then
      echo "MAIN_PROCESS_ALIVE phase=$phase t=${elapsed}s pid=$(adb shell pidof "$PKG" | tr -d '\r')"
    else
      echo "MAIN_PROCESS_DEAD phase=$phase t=${elapsed}s"
    fi
  done
}

echo "=== PHASE v24: create loaded history ==="
adb uninstall "$PKG" >/dev/null 2>&1 || true
adb install /tmp/visitor-v24.apk || fail "v24 install failed"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb logcat -c || true
adb shell dumpsys package "$PKG" | grep -E 'versionCode=|versionName=' | head -4 || true
tap_start v24
# Three minutes is enough for source cache/history/cooldown state to exist;
# the upgrade below deliberately does not clear it.
observe v24 120
dump_ui /tmp/ui-v24-final.xml
cp /tmp/ui-v24-final.xml shots/ui-v24-final.xml 2>/dev/null || true
echo "=== v24 final before upgrade ==="
print_ui /tmp/ui-v24-final.xml
adb shell pidof "$PKG" >/dev/null 2>&1 || fail "main process dead after v24 history phase"

echo "=== PHASE v25: in-place upgrade, history preserved ==="
adb install -r /tmp/visitor-v25.apk || fail "v25 upgrade install failed"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell dumpsys package "$PKG" | grep -E 'versionCode=|versionName=' | head -4 || true
# Do not pm clear: this is the loaded-history condition under test.
tap_start v25
observe v25 360
dump_ui /tmp/ui-v25-final.xml
cp /tmp/ui-v25-final.xml shots/ui-v25-final.xml 2>/dev/null || true
echo "=== v25 final ==="
print_ui /tmp/ui-v25-final.xml

PROCESS_ALIVE=0
timeout 20 adb shell pidof "$PKG" >/dev/null 2>&1 && PROCESS_ALIVE=1
echo "PROCESS_ALIVE_AFTER_V25=$PROCESS_ALIVE"
timeout 30 adb exec-out screencap -p > emulator-screenshot.png 2>/dev/null || true
timeout 30 adb logcat -d > emulator-logcat.txt 2>/dev/null || true
echo "=== logcat fatal/start-failure tail ==="
grep -E "FATAL EXCEPTION|Process: com.muse.visitor|Force stopping com.muse.visitor|stop com.muse.visitor due to start failure|ANR in com.muse.visitor" emulator-logcat.txt | tail -50 || true

python3 - <<'PY'
import glob, re, sys

files = sorted(glob.glob('/tmp/ui-v25-*.xml'))
best = {'lanes': 0, 'want': 0, 'busy': 0, 'unique': 0, 'ready': 0,
        'usableReady': 0, 'forceEnqueued': 0, 'sent': 0, 'loaded': 0}
seen_v25 = False
seen_country_line = False
cc_sent = cc_loaded = cc_sent_sum = cc_loaded_sum = 0
for path in files:
    x = open(path, encoding='utf-8', errors='ignore').read()
    texts = re.findall(r'text="([^"]+)"', x)
    joined = '\n'.join(texts)
    if 'Visitor v25' in joined:
        seen_v25 = True
    for m in re.finditer(r'Status:\s*lanes\s+(\d+)/(\d+)\s+busy\s+(\d+)\s+unique proxies\s+(\d+)\s+ready\s+(\d+)', joined):
        lanes, want, busy, unique, ready = map(int, m.groups())
        best['lanes'] = max(best['lanes'], lanes)
        best['want'] = max(best['want'], want)
        best['busy'] = max(best['busy'], busy)
        best['unique'] = max(best['unique'], unique)
        best['ready'] = max(best['ready'], ready)
    for pat in (r'قابل للاستعمال\s+(\d+)', r'قابل\s+(\d+)'):
        for m in re.finditer(pat, joined):
            best['usableReady'] = max(best['usableReady'], int(m.group(1)))
    for pat in (r'قسري\s+(\d+)', r'forceEnqueued[^\d]*(\d+)'):
        for m in re.finditer(pat, joined):
            best['forceEnqueued'] = max(best['forceEnqueued'], int(m.group(1)))
    for m in re.finditer(r'Sent \(تراكمي\):\s*(\d+)', joined):
        best['sent'] = max(best['sent'], int(m.group(1)))
    for m in re.finditer(r'Loaded \(JS done, تراكمي\):\s*(\d+)', joined):
        best['loaded'] = max(best['loaded'], int(m.group(1)))


    if 'دول الزيارات' in joined:
        seen_country_line = True
    for m in re.finditer(r'(?:^|[\s])((?:[A-Z]{2})|\?\?)\s+(\d+)/(\d+)', joined):
        cc_sent = max(cc_sent, int(m.group(2)))
        cc_loaded = max(cc_loaded, int(m.group(3)))
        cc_sent_sum = max(cc_sent_sum, sum(int(a) for _, a, _ in re.findall(r'(?:^|[\s])((?:[A-Z]{2})|\?\?)\s+(\d+)/(\d+)', joined)))
        cc_loaded_sum = max(cc_loaded_sum, sum(int(b) for _, _, b in re.findall(r'(?:^|[\s])((?:[A-Z]{2})|\?\?)\s+(\d+)/(\d+)', joined)))

print('COUNTRY_LINE seen=%s max_sent=%d max_loaded=%d sum_sent=%d sum_loaded=%d' % (seen_country_line, cc_sent, cc_loaded, cc_sent_sum, cc_loaded_sum))
print('RESULT_V25_LOADED_HISTORY ' + ' '.join(f'{k}={v}' for k, v in best.items()) + f' seen_v25={seen_v25}')
checks = {
    'seen_v25': seen_v25,
    'lanes>0': best['lanes'] > 0,
    'busy>0': best['busy'] > 0,
    'usableReady>0': best['usableReady'] > 0,
    'forceEnqueued>0': best['forceEnqueued'] > 0,
    'country_line': seen_country_line,
    'country_sent>0': cc_sent_sum > 0,
    'country_loaded>0': cc_loaded_sum > 0,
}
print('CHECKS ' + ' '.join(f'{k}={v}' for k, v in checks.items()))
if not all(checks.values()):
    print('VERIFY_FAIL: v25 loaded-history thresholds not met')
    sys.exit(1)
print('VERIFY_PASS: v25 loaded-history lanes/busy/country sent+loaded evidence present')
PY
[ "$PROCESS_ALIVE" = 1 ] || fail "main process dead after v25 phase"
if grep -A2 "FATAL EXCEPTION" emulator-logcat.txt | grep -q "Process: com.muse.visitor"; then
  fail "FATAL EXCEPTION in com.muse.visitor found in logcat"
fi
if grep -q "stop com.muse.visitor due to start failure" emulator-logcat.txt; then
  fail "Android start-failure force-stop found in logcat"
fi
if grep -q "Can't set data directory suffix" emulator-logcat.txt; then fail "suffix error in logcat"; fi
echo "VERIFY_PASS_PROCESS_ALIVE"
