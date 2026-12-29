#!/bin/bash
set -x
base64 -d visitor-apk.b64 > /tmp/visitor.apk
adb install -r /tmp/visitor.apk || exit 1
adb shell pm grant com.muse.visitor android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -n com.muse.visitor/.Main
sleep 5
for i in 1 2 3 4 5; do adb shell input swipe 500 1800 500 600 300; sleep 1; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui0.xml >/dev/null 2>&1; grep -q 'text="Start"' /tmp/ui0.xml && break; done
python3 - <<'PY'
import re,subprocess
x=open('/tmp/ui0.xml',encoding='utf-8',errors='ignore').read()
m=re.search(r'text="Start"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
print('START_BOUNDS',m.groups() if m else None)
if m:
 a,b,c,d=map(int,m.groups()); subprocess.run(['adb','shell','input','tap',str((a+c)//2),str((b+d)//2)])
PY
for i in 1 2 3 4 5 6; do
  sleep 30
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui$i.xml >/dev/null 2>&1
  echo "=== t=$((i*30))s ==="
  python3 -c "
import re,sys
x=open('/tmp/ui$i.xml',encoding='utf-8',errors='ignore').read()
for t in re.findall(r'text=\"([^\"]+)\"',x):
 if any(k in t for k in ['Status:','lanes','مراحل','طابور','جاهز','Sent','Loaded','تشخيص','استُخدم','الحية']): print(t)
"
  adb shell pidof com.muse.visitor || echo MAIN_PROCESS_DEAD
done
adb exec-out screencap -p > emulator-screenshot.png || true
adb logcat -d > emulator-logcat.txt || true
grep -iE "FATAL|AndroidRuntime|com.muse.visitor" emulator-logcat.txt | tail -50 || true
cp /tmp/ui*.xml emulator-screenshot.png emulator-logcat.txt . 2>/dev/null || true
mkdir -p shots; cp /tmp/ui*.xml shots/ 2>/dev/null || true
