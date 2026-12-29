#!/bin/bash
# v25 loaded-history verification:
# 1) install v24 and run it to create real history/cache/counters;
# 2) upgrade in place to v25 (adb install -r, NO pm clear, NO uninstall);
# 3) run v25, require history preserved + lanes + country counters;
# 4) force-stop + restart, require country counters persisted.
# Exit: 0 PASS, 1 FAIL, 2 INCONCLUSIVE (no history / proxy starvation).
set -u
set -o pipefail

PKG=com.muse.visitor
V24_SECONDS="${V24_SECONDS:-180}"
V25_SECONDS="${V25_SECONDS:-360}"
RESTART_SECONDS="${RESTART_SECONDS:-90}"
mkdir -p shots

find_b64() { # $1=env override $2=basename
  if [ -n "$1" ] && [ -f "$1" ]; then echo "$1"; return; fi
  for p in "ci/$2" "./$2"; do [ -f "$p" ] && { echo "$p"; return; }; done
}
V24_B64_FILE="$(find_b64 "${V24_B64:-}" visitor-v24.apk.b64)"
V25_B64_FILE="$(find_b64 "${V25_B64:-}" visitor-v25.apk.b64)"

evidence() {
  timeout 30 adb exec-out screencap -p > screen.png 2>/dev/null || true
  timeout 30 adb logcat -d > logcat.txt 2>/dev/null || true
  cp shots/ui-*.xml . 2>/dev/null || true
}
fail() { echo "VERIFY_FAIL: $*"; evidence
  grep -iE "FATAL EXCEPTION|AndroidRuntime" logcat.txt 2>/dev/null | tail -50 || true
  exit 1; }
inconclusive() { echo "VERIFY_INCONCLUSIVE: $*"; evidence; exit 2; }

[ -n "$V24_B64_FILE" ] || fail "visitor-v24.apk.b64 missing (ci/ or root)"
[ -n "$V25_B64_FILE" ] || fail "visitor-v25.apk.b64 missing (ci/ or root)"
base64 -d "$V24_B64_FILE" > /tmp/visitor-v24.apk || fail "cannot decode v24"
base64 -d "$V25_B64_FILE" > /tmp/visitor-v25.apk || fail "cannot decode v25"
echo "APK_SHA256 v24=$(sha256sum /tmp/visitor-v24.apk | awk '{print $1}')"
echo "APK_SHA256 v25=$(sha256sum /tmp/visitor-v25.apk | awk '{print $1}')"
cmp -s /tmp/visitor-v24.apk /tmp/visitor-v25.apk && fail "v24 and v25 APKs identical"

# --- UI parser: best/last metrics over ui xml files -> one JSON line ---
cat > /tmp/parse_ui.py <<'PY'
import glob, html, json, re, sys
best = dict(version=0, lanes=0, want=0, busy=0, unique=0, ready=0,
            usableReady=0, sent=0, loaded=0, usedAlive=0, total=0)
last = dict(sent=0, loaded=0, usedAlive=0, total=0, cacheMB=0.0,
            ctrySent=0, ctryLoaded=0, ctryReal=0, ctryLine=0, blkCtryLine=0)
equal = 0
for path in sorted(glob.glob(sys.argv[1])):
    x = html.unescape(open(path, encoding='utf-8', errors='ignore').read())
    joined = '\n'.join(re.findall(r'text="([^"]+)"', x))
    m = re.search(r'(?:Visitor|الزوار) v(\d+)', joined)
    if m: best['version'] = max(best['version'], int(m.group(1)))
    for m in re.finditer(r'Status:\s*lanes\s+(\d+)/(\d+)\s+busy\s+(\d+)\s+'
                         r'unique proxies\s+(\d+)\s+ready\s+(\d+)', joined):
        lanes, want, busy, unique, ready = map(int, m.groups())
        best.update(lanes=max(best['lanes'], lanes), want=max(best['want'], want),
                    busy=max(best['busy'], busy), unique=max(best['unique'], unique),
                    ready=max(best['ready'], ready))
    for m in re.finditer(r'المسارات النشطة:\s*(\d+)\s*\|\s*بروكسيات مختلفة الآن:\s*(\d+)', joined):
        if int(m.group(1)) > 0 and m.group(1) == m.group(2): equal = 1
    texts = re.findall(r'text="([^"]+)"', x)
    def after(label):
        for i,t in enumerate(texts):
            if t == label and i+1 < len(texts): return texts[i+1]
        return None
    def numof(v):
        if not v: return None
        mm = re.search(r'([\d,]+)', v)
        return int(mm.group(1).replace(',','')) if mm else None
    kv = after('مسارات نشطة / مطلوبة')
    if kv:
        mm = re.search(r'(\d+)\s*/\s*(\d+)', kv)
        if mm:
            lanes, want = int(mm.group(1)), int(mm.group(2))
            best.update(lanes=max(best['lanes'],lanes), want=max(best['want'],want),
                        busy=max(best['busy'],lanes))
    dv = after('بروكسيات مختلفة الآن')
    if dv:
        dn = numof(dv)
        if dn is not None:
            best['unique'] = max(best['unique'], dn)
            if '✓' in dv and dn > 0: equal = 1
    for key,label in [('usableReady','جاهز للاستعمال الآن'),('sent','أُرسلت'),
                      ('loaded','حُمّلت بنجاح'),('usedAlive','بروكسيات زارت فعلاً')]:
        n = numof(after(label))
        if n is not None:
            best[key] = max(best[key], n)
            if key in last: last[key] = n
    for key, pat in [('usableReady', r'قابل للاستعمال\s+(\d+)'),
                     ('sent', r'Sent \(تراكمي\):\s*(\d+)'),
                     ('loaded', r'Loaded \(JS done, تراكمي\):\s*(\d+)'),
                     ('usedAlive', r'استُخدم من الحي فعلاً:\s*(\d+)'),
                     ('total', r'العدد الكلي للمرشحين:\s*(\d+)')]:
        for m in re.finditer(pat, joined):
            best[key] = max(best[key], int(m.group(1)))
    # last-file values (files are time-sorted by name)
    for key, pat in [('sent', r'Sent \(تراكمي\):\s*(\d+)'),
                     ('loaded', r'Loaded \(JS done, تراكمي\):\s*(\d+)'),
                     ('usedAlive', r'استُخدم من الحي فعلاً:\s*(\d+)'),
                     ('total', r'العدد الكلي للمرشحين:\s*(\d+)')]:
        ms = re.findall(pat, joined)
        if ms: last[key] = int(ms[-1])
    ms = re.findall(r'ذاكرة المصادر المحفوظة:\s*\d+\s*مصدراً،\s*([\d.]+)\s*MB', joined)
    if ms: last['cacheMB'] = float(ms[-1])
    ms = re.findall(r'دول الزيارات \(مرسل/محمّل\):([^\n]*)', joined)
    if ms:
        last['ctryLine'] = 1
        pairs = re.findall(r'([A-Z]{2}|غير معروفة|\?\?)\s+(\d+)/(\d+)', ms[-1])
        last['ctrySent'] = sum(int(a) for _, a, _ in pairs)
        last['ctryLoaded'] = sum(int(b) for _, _, b in pairs)
        last['ctryReal'] = sum(1 for cc, _, _ in pairs if cc not in ('??','غير معروفة'))
    if 'دول الكتلة الحالية:' in joined: last['blkCtryLine'] = 1
print(json.dumps({'best': best, 'last': last, 'lanesEqualDistinct': equal}))
PY
parse() { python3 /tmp/parse_ui.py "$1"; }
jget() { python3 -c "import json,sys;print(json.load(sys.stdin)$1)" <<<"$2"; }

dump_ui() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  timeout 25 adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1 || true
  [ -s "$1" ] || echo '<hierarchy/>' > "$1"
}
print_ui() {
  python3 - "$1" <<'PY'
import html, re, sys
x = html.unescape(open(sys.argv[1], encoding='utf-8', errors='ignore').read())
keys = ('Visitor v', 'الزوار v', 'يعمل', 'متوقف', 'مسارات', 'بروكسيات مختلفة',
        'جاهز', 'أُرسلت', 'حُمّلت', 'دول الزيارات', 'دول الكتلة', 'الكتلة الحالية')
for t in re.findall(r'text="([^"]+)"', x):
    if any(k in t for k in keys): print(t)
PY
}
tap_start() { # safe even if service auto-restarted (plain startService)
  local phase="$1" i
  adb shell am start -n "$PKG/.Main" >/dev/null || fail "cannot start Main in $phase"
  sleep 5
  for i in 1 2 3 4 5 6 7 8 9 10 11 12; do
    dump_ui /tmp/ui-start.xml
    # Dismiss system dialogs that can cover the app on a cold emulator
    # (launcher ANR "Wait", permission "Allow") and retry.
    for dlg in Wait Allow "Close app"; do
      if grep -q "text=\"$dlg\"" /tmp/ui-start.xml && ! grep -qE 'text="(Start|▶ تشغيل)"' /tmp/ui-start.xml; then
        DLG="$dlg" python3 - <<'PYEOF' || true
import os, re, subprocess
x = open('/tmp/ui-start.xml', encoding='utf-8', errors='ignore').read()
m = re.search(r'text="' + re.escape(os.environ['DLG']) + r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)
print('DIALOG_TAP', os.environ['DLG'], m.groups() if m else None)
if m:
    a, b, c, d = map(int, m.groups())
    subprocess.run(['adb', 'shell', 'input', 'tap', str((a+c)//2), str((b+d)//2)], check=False)
PYEOF
        sleep 3
        adb shell am start -n "$PKG/.Main" >/dev/null 2>&1 || true
        sleep 3
        break
      fi
    done
    dump_ui /tmp/ui-start.xml
    if grep -qE 'text="(Start|▶ تشغيل)"' /tmp/ui-start.xml; then
      python3 - <<'PY' || exit 1
import re, subprocess, sys
x = open('/tmp/ui-start.xml', encoding='utf-8', errors='ignore').read()
m = re.search(r'text="(?:Start|▶ تشغيل)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)
print('START_BOUNDS', m.groups() if m else None)
if not m: sys.exit(1)
a, b, c, d = map(int, m.groups())
subprocess.run(['adb', 'shell', 'input', 'tap', str((a+c)//2), str((b+d)//2)])
PY
      echo "START_TAPPED phase=$phase attempt=$i"; return 0
    fi
    adb shell input swipe 500 1800 500 600 300 >/dev/null 2>&1 || true
    sleep 1
  done
  print_ui /tmp/ui-start.xml || true
  fail "Start button not found in $phase"
}
observe() { # phase seconds
  local phase="$1" seconds="$2" elapsed=0
  while [ "$elapsed" -lt "$seconds" ]; do
    sleep 30; elapsed=$((elapsed + 30))
    printf -v stamp '%03d' "$elapsed"   # zero-padded: name sort = time sort
    dump_ui "shots/ui-${phase}-${stamp}.xml"
    echo "=== phase=$phase t=${elapsed}s ==="
    print_ui "shots/ui-${phase}-${stamp}.xml"
    if adb shell pidof "$PKG" >/dev/null 2>&1; then
      echo "MAIN_PROCESS_ALIVE phase=$phase t=${elapsed}s"
    else
      echo "MAIN_PROCESS_DEAD phase=$phase t=${elapsed}s"
    fi
  done
}
pkg_field() { adb shell dumpsys package "$PKG" 2>/dev/null | tr -d '\r' \
  | grep -m1 "$1" | sed 's/^ *//'; }

echo "=== PHASE v24: create loaded history ==="
adb uninstall "$PKG" >/dev/null 2>&1 || true   # only here, before v24
adb install /tmp/visitor-v24.apk || fail "v24 install failed"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb logcat -c || true
pkg_field 'versionCode='; FIRST_INSTALL_V24="$(pkg_field 'firstInstallTime=')"
echo "FIRST_INSTALL_V24 $FIRST_INSTALL_V24"
tap_start v24
observe v24 "$V24_SECONDS"
BASE="$(parse 'shots/ui-v24-*.xml')"; echo "BASELINE_V24 $BASE"
if [ "$(jget "['last']['sent']" "$BASE")" -lt 1 ]; then
  echo "history thin, extending v24 phase by 120s once"
  observe v24x 120
  BASE="$(parse 'shots/ui-v24*.xml')"; echo "BASELINE_V24_EXT $BASE"
fi
adb shell pidof "$PKG" >/dev/null 2>&1 || fail "main process dead after v24 phase"
HISTORY_OK="$(python3 -c "
import json,sys; d=json.loads(sys.argv[1])['last']
print(1 if d['sent']>=1 and (d['cacheMB']>0 or d['total']>0) else 0)" "$BASE")"
[ "$HISTORY_OK" = 1 ] || inconclusive "v24 created no real history: $BASE"

echo "=== PHASE v25: in-place upgrade, history preserved (NO pm clear) ==="
adb install -r /tmp/visitor-v25.apk || fail "v25 upgrade install failed"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
pkg_field 'versionCode='; pkg_field 'lastUpdateTime='
FIRST_INSTALL_V25="$(pkg_field 'firstInstallTime=')"
echo "FIRST_INSTALL_V25 $FIRST_INSTALL_V25"
tap_start v25
observe v25 "$V25_SECONDS"
V25="$(parse 'shots/ui-v25-*.xml')"; echo "RESULT_V25 $V25"
FIRST25="$(parse 'shots/ui-v25-030.xml')"; echo "FIRST_V25_SAMPLE $FIRST25"

echo "=== PHASE restart: country counters must persist ==="
adb shell am force-stop "$PKG" || true
sleep 3
tap_start restart
observe restart "$RESTART_SECONDS"
RE="$(parse 'shots/ui-restart-*.xml')"; echo "RESULT_RESTART $RE"

PROCESS_ALIVE=0
timeout 20 adb shell pidof "$PKG" >/dev/null 2>&1 && PROCESS_ALIVE=1
echo "PROCESS_ALIVE_AFTER_RESTART=$PROCESS_ALIVE"
evidence
echo "=== logcat fatal/start-failure/suffix tail ==="
grep -E "FATAL EXCEPTION|Process: com.muse.visitor|stop com.muse.visitor due to start failure|ANR in com.muse.visitor|setDataDirectorySuffix" \
  logcat.txt | tail -50 || true

python3 - "$BASE" "$FIRST25" "$V25" "$RE" "$FIRST_INSTALL_V24" "$FIRST_INSTALL_V25" <<'PY'
import json, re, sys
base, first, v25, re_ = (json.loads(a) for a in sys.argv[1:5])
same_install = sys.argv[5].split('=',1)[-1] == sys.argv[6].split('=',1)[-1] \
               and '=' in sys.argv[5]
b, f, v, r = base['last'], first['last'], v25, re_['last']
d_sent = v['last']['sent'] - b['sent']
d_loaded = v['last']['loaded'] - b['loaded']
print(f"RESULT_V25_LOADED_HISTORY deltaSent={d_sent} deltaLoaded={d_loaded} "
      f"lanes={v['best']['lanes']}/{v['best']['want']} busy={v['best']['busy']} "
      f"usableReady={v['best']['usableReady']} ctrySent={v['last']['ctrySent']} "
      f"ctryLoaded={v['last']['ctryLoaded']} ctryReal={v['last']['ctryReal']} "
      f"ctrySentAfterRestart={r['ctrySent']}")
if v['best']['usableReady'] == 0 and d_sent < 10:
    print("VERIFY_INCONCLUSIVE: proxy starvation (usableReady=0 all samples)")
    sys.exit(2)
checks = {
 'same_install_no_wipe': same_install,
 'seen_v25': v['best']['version'] >= 25,
 'history_sent_kept': f['sent'] >= b['sent'],
 'history_loaded_kept': f['loaded'] >= b['loaded'],
 'history_usedAlive_kept': f['usedAlive'] >= b['usedAlive'],
 'lanes>=3': v['best']['lanes'] >= 3,
 'busy>=3': v['best']['busy'] >= 3,
 'lanes_equal_distinct_once': v['lanesEqualDistinct'] == 1,
 'usableReady>0': v['best']['usableReady'] > 0,
 'deltaSent>=10': d_sent >= 10,
 'deltaLoaded>=1': d_loaded >= 1,
 'country_line_present': v['last']['ctryLine'] == 1,
 'block_country_line_present': v['last']['blkCtryLine'] == 1,
 'country_sent_counts': v['last']['ctrySent'] > 0
     and v['last']['ctrySent'] >= 0.5 * d_sent,
 'country_loaded_sane': v['last']['ctryLoaded']
     <= d_loaded + max(5, 0.1 * d_loaded)
     and (d_loaded < 5 or v['last']['ctryLoaded'] >= 1),
 'country_persisted_restart': r['ctrySent'] >= 0.8 * v['last']['ctrySent']
     and r['sent'] >= v['last']['sent'],
}
print('CHECKS ' + ' '.join(f'{k}={val}' for k, val in checks.items()))
if v['last']['ctryReal'] == 0:
    print('WARN_COUNTRY_ALL_UNKNOWN: only ?? countries after v25 phase')
if not all(checks.values()):
    print('VERIFY_FAIL: v25 loaded-history checks not met'); sys.exit(1)
print('VERIFY_PASS: v25 upgrade preserved history, lanes ran, countries counted')
PY
RC=$?
[ "$RC" = 2 ] && exit 2
[ "$RC" = 0 ] || fail "v25 checks failed (rc=$RC)"
[ "$PROCESS_ALIVE" = 1 ] || fail "main process dead after restart phase"
if grep -A2 "FATAL EXCEPTION" logcat.txt | grep -q "Process: com.muse.visitor"; then
  fail "FATAL EXCEPTION in com.muse.visitor found in logcat"
fi
grep -q "stop com.muse.visitor due to start failure" logcat.txt \
  && fail "Android start-failure force-stop found in logcat"
echo "VERIFY_PASS_PROCESS_ALIVE"
