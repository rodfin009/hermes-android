#!/bin/bash
# v26 loaded-history verification (hang fix):
# 1) install v25 and run 180s to create real history/cache/counters;
# 2) upgrade in place to v26 (adb install -r preserves app data);
# 3) run v26 for 360s, require process alive, lanes/busy/usableReady/
#    sent/tested evidence from the Arabic UI, no FATAL/ANR/start-failure.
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

[ -f visitor-v25.apk.b64 ] || fail "visitor-v25.apk.b64 missing"
[ -f visitor-v26.apk.b64 ] || fail "visitor-v26.apk.b64 missing"
base64 -d visitor-v25.apk.b64 > /tmp/visitor-v25.apk || fail "cannot decode v25"
base64 -d visitor-v26.apk.b64 > /tmp/visitor-v26.apk || fail "cannot decode v26"
echo "APK_MD5 v25=$(md5sum /tmp/visitor-v25.apk | awk '{print $1}') v26=$(md5sum /tmp/visitor-v26.apk | awk '{print $1}')"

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
keys = ('الزوار v', 'يعمل', 'متوقف', 'مسارات', 'مشغولة', 'قابل للاستعمال',
        'أُرسلت', 'حُمّلت', 'فُحص', 'كل المرشحين', 'الكتلة الحالية',
        'مرسل', 'دول الزيارات', 'طابور الفحص', 'قسري', 'نبض حلقة')
texts = re.findall(r'text="([^"]+)"', x)
for i, t in enumerate(texts):
    if any(k in t for k in keys):
        nxt = texts[i+1] if i+1 < len(texts) else ''
        print(t, '|', nxt if nxt and not any(k in nxt for k in keys) else '')
PY
}

tap_text() {
  # tap first node whose text contains $1; returns 0 if tapped
  local needle="$1" file="$2"
  python3 - "$needle" "$file" <<'PY'
import re, subprocess, sys
needle, path = sys.argv[1], sys.argv[2]
x = open(path, encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
    if needle in m.group(1):
        a, b, c, d = map(int, m.groups()[1:])
        if c > a and d > b:
            print('TAP', needle, (a+c)//2, (b+d)//2)
            subprocess.run(['adb', 'shell', 'input', 'tap', str((a+c)//2), str((b+d)//2)])
            sys.exit(0)
sys.exit(1)
PY
}

tap_start() {
  local phase="$1" i
  adb shell am start -n "$PKG/.Main" >/dev/null || fail "cannot start Main in $phase"
  sleep 8
  for i in $(seq 1 15); do
    dump_ui /tmp/ui-start.xml
    echo "START_SEARCH phase=$phase attempt=$i ui_bytes=$(wc -c < /tmp/ui-start.xml)"
    if tap_text "تشغيل" /tmp/ui-start.xml; then
      echo "START_TAPPED phase=$phase attempt=$i"
      return 0
    fi
    if [ $((i % 5)) -eq 0 ]; then
      # fallback: start the service directly, then bring Main forward;
      # the Start button text remains in the UI for the tap check
      adb shell am start-foreground-service -n "$PKG/.Svc" >/dev/null 2>&1 || true
      sleep 2
      adb shell am start -n "$PKG/.Main" >/dev/null 2>&1 || true
    fi
    sleep 3
  done
  print_ui /tmp/ui-start.xml || true
  fail "Start button not found in $phase"
}

expand_sections() {
  # open stock + diagnostics once (tap only the closed "▸" headers;
  # tapping an open header would toggle it shut again)
  local i stock_done=0 diag_done=0
  for i in $(seq 1 14); do
    dump_ui /tmp/ui-expand.xml
    if [ "$stock_done" = 0 ] && tap_text "▸ مخزون البروكسيات" /tmp/ui-expand.xml; then
      stock_done=1; sleep 1; dump_ui /tmp/ui-expand.xml
    fi
    if [ "$diag_done" = 0 ] && tap_text "▸ التشخيص المتقدم" /tmp/ui-expand.xml; then
      diag_done=1; sleep 1
    fi
    echo "EXPAND attempt=$i stock=$stock_done diag=$diag_done"
    if [ "$stock_done" = 1 ] && [ "$diag_done" = 1 ]; then
      echo "SECTIONS_EXPANDED attempt=$i"
      return 0
    fi
    adb shell input swipe 500 1900 500 500 300 >/dev/null 2>&1 || true
    sleep 1
  done
  echo "SECTIONS_NOT_FULLY_EXPANDED stock=$stock_done diag=$diag_done (continuing)"
}
scroll_top() {
  # start inside the ScrollView (below fixed header/buttons)
  local i
  for i in 1 2 3 4 5 6 7 8; do
    adb shell input swipe 500 1000 500 1950 250 >/dev/null 2>&1 || true
    sleep 1
  done
  dump_ui /tmp/ui-top.xml
  echo "=== after scroll_top ==="
  print_ui /tmp/ui-top.xml
}
scroll_capture() {
  # step down capturing every screen so stock+diag rows enter the parse
  local i
  for i in $(seq 1 18); do
    adb shell input swipe 500 1950 500 450 300 >/dev/null 2>&1 || true
    sleep 1
    dump_ui "/tmp/ui-v26-scroll-${i}.xml"
    echo "=== v26 scroll capture $i ==="
    print_ui "/tmp/ui-v26-scroll-${i}.xml"
  done
}
observe() {
  local phase="$1" seconds="$2" step=30 elapsed=0
  while [ "$elapsed" -lt "$seconds" ]; do
    sleep "$step"
    elapsed=$((elapsed + step))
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

echo "=== PHASE v25: create loaded history (180s) ==="
adb uninstall "$PKG" >/dev/null 2>&1 || true
adb install /tmp/visitor-v25.apk || fail "v25 install failed"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb logcat -c || true
adb shell dumpsys package "$PKG" | grep -E 'versionCode=|versionName=' | head -4 || true
tap_start v25
observe v25 180
dump_ui /tmp/ui-v25-final.xml
cp /tmp/ui-v25-final.xml shots/ui-v25-final.xml 2>/dev/null || true
echo "=== v25 final before upgrade ==="
print_ui /tmp/ui-v25-final.xml
adb shell pidof "$PKG" >/dev/null 2>&1 || fail "main process dead after v25 history phase"

echo "=== PHASE v26: in-place upgrade, history preserved, run 360s ==="
adb install -r /tmp/visitor-v26.apk || fail "v26 upgrade install failed"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell dumpsys package "$PKG" | grep -E 'versionCode=|versionName=' | head -4 || true
# Do not pm clear: this is the loaded-history condition under test.
tap_start v26
expand_sections
scroll_top
observe v26 360
scroll_capture
dump_ui /tmp/ui-v26-final.xml
cp /tmp/ui-v26-final.xml shots/ui-v26-final.xml 2>/dev/null || true
echo "=== v26 final ==="
print_ui /tmp/ui-v26-final.xml

PROCESS_ALIVE=0
timeout 20 adb shell pidof "$PKG" >/dev/null 2>&1 && PROCESS_ALIVE=1
echo "PROCESS_ALIVE_AFTER_V26=$PROCESS_ALIVE"
timeout 30 adb exec-out screencap -p > emulator-screenshot.png 2>/dev/null || true
timeout 30 adb logcat -d > emulator-logcat.txt 2>/dev/null || true
echo "=== logcat fatal/start-failure tail ==="
grep -E "FATAL EXCEPTION|Process: com.muse.visitor|Force stopping com.muse.visitor|stop com.muse.visitor due to start failure|ANR in com.muse.visitor" emulator-logcat.txt | tail -50 || true

python3 - <<'PY' || fail "v26 thresholds not met (see RESULT_V26 above)"
import glob, re, sys

def num(s):
    return int(s.replace(',', '').replace('٬', ''))

files = sorted(glob.glob('/tmp/ui-v26-*.xml'))
best = {'lanes': 0, 'want': 0, 'busy': 0, 'distinct': 0, 'ready': 0,
        'usableReady': 0, 'sent': 0, 'loaded': 0, 'tested': 0,
        'total': 0, 'usedAlive': 0, 'forceEnqueued': 0}
seen_v26 = False
for path in files:
    x = open(path, encoding='utf-8', errors='ignore').read()
    texts = re.findall(r'text="([^"]+)"', x)
    joined = '\n'.join(texts)
    if 'الزوار v26' in joined:
        seen_v26 = True
    for m in re.finditer(r'مسارات\s+(\d+)\s+من\s+(\d+)،\s+مشغولة\s+(\d+)،\s+بروكسيات مختلفة\s+(\d+)،\s+جاهز\s+(\d+)', joined):
        lanes, want, busy, distinct, ready = map(int, m.groups())
        best['lanes'] = max(best['lanes'], lanes)
        best['want'] = max(best['want'], want)
        best['busy'] = max(best['busy'], busy)
        best['distinct'] = max(best['distinct'], distinct)
        best['ready'] = max(best['ready'], ready)
    for m in re.finditer(r'المسارات: مشغولة\s+(\d+)', joined):
        best['busy'] = max(best['busy'], int(m.group(1)))
    for m in re.finditer(r'قابل للاستعمال\s+(\d+)', joined):
        best['usableReady'] = max(best['usableReady'], int(m.group(1)))
    for m in re.finditer(r'قسري\s+(\d+)', joined):
        best['forceEnqueued'] = max(best['forceEnqueued'], int(m.group(1)))
    # label -> next text node value rows
    for i, t in enumerate(texts[:-1]):
        v = texts[i+1].strip()
        if t == 'أُرسلت' and re.fullmatch(r'[\d,]+', v):
            best['sent'] = max(best['sent'], num(v))
        elif t == 'حُمّلت بنجاح' and re.fullmatch(r'[\d,]+', v):
            best['loaded'] = max(best['loaded'], num(v))
        elif t == 'بروكسيات زارت فعلاً' and re.fullmatch(r'[\d,]+', v):
            best['usedAlive'] = max(best['usedAlive'], num(v))
        elif t == 'كل المرشحين' and re.fullmatch(r'[\d,]+', v):
            best['total'] = max(best['total'], num(v))
        elif t == 'فُحص منهم':
            m = re.match(r'([\d,]+)', v)
            if m:
                best['tested'] = max(best['tested'], num(m.group(1)))
        elif t == 'مسارات نشطة / مطلوبة':
            m = re.match(r'(\d+)\s*/\s*(\d+)', v)
            if m:
                best['lanes'] = max(best['lanes'], int(m.group(1)))
                best['want'] = max(best['want'], int(m.group(2)))
        elif t in ('جاهز للاستعمال الآن', 'قابل للاستعمال الآن') and re.fullmatch(r'[\d,]+', v):
            best['usableReady'] = max(best['usableReady'], num(v))

print('RESULT_V26_LOADED_HISTORY ' + ' '.join(f'{k}={v}' for k, v in best.items()) + f' seen_v26={seen_v26}')
checks = {
    'seen_v26': seen_v26,
    'lanes>0': best['lanes'] > 0,
    'busy>0': best['busy'] > 0,
    'usableReady>0': best['usableReady'] > 0,
    'sent>0': best['sent'] > 0,
    'tested>0': best['tested'] > 0,
}
print('CHECKS ' + ' '.join(f'{k}={v}' for k, v in checks.items()))
if not all(checks.values()):
    print('VERIFY_FAIL: v26 loaded-history thresholds not met')
    sys.exit(1)
print('VERIFY_PASS: v26 loaded-history lanes/busy/usableReady/sent/tested evidence present')
PY
[ "$PROCESS_ALIVE" = 1 ] || fail "main process dead after v26 phase"
if grep -A2 "FATAL EXCEPTION" emulator-logcat.txt | grep -q "Process: com.muse.visitor"; then
  fail "FATAL EXCEPTION in com.muse.visitor found in logcat"
fi
if grep -q "stop com.muse.visitor due to start failure" emulator-logcat.txt; then
  fail "Android start-failure force-stop found in logcat"
fi
if grep -q "ANR in com.muse.visitor" emulator-logcat.txt; then
  fail "ANR in com.muse.visitor found in logcat"
fi
echo "VERIFY_PASS_PROCESS_ALIVE"
