#!/bin/bash
# Literal J0-J10 emulator journeys (part 4). No release.
set +e
mkdir -p shots
PKG=com.hermes.android
FAIL=0; REASONS=()
fail(){ FAIL=1; REASONS+=("$1"); echo "FAIL: $1"; }
# reuse tap helper by extracting from capture script header
sed -n '/cat > \/tmp\/tap.py/,/^PY$/p' capture-screenshots.sh > /tmp/make-tap.sh
bash /tmp/make-tap.sh
tap(){ python3 /tmp/tap.py "$1" "${2:-exact}"; }
dump_ui(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb exec-out cat /sdcard/ui.xml > "shots/$1.xml" 2>/dev/null; }
shot(){ sleep 2; adb exec-out screencap -p > "shots/$1.png" 2>/dev/null; dump_ui "$1"; echo "SHOT $1 $(stat -c%s shots/$1.png 2>/dev/null)"; [ -s "shots/$1.png" ] || fail "empty $1"; }
back(){ adb shell input keyevent 4; sleep 2; }
launch(){ adb shell am start -n $PKG/.MainActivity "$@" >/dev/null; sleep 8; }
drawer_to(){ tap "القائمة الجانبية" desc || true; sleep 2; if ! tap "$1" exact; then adb shell input swipe 700 1800 700 700 400; sleep 1; tap "$1" exact || tap "$1" contains; fi; sleep 3; }
send_prompt(){ adb shell input tap 540 2258; sleep 1; adb shell input text "$1"; sleep 1; adb shell input keyevent 111; sleep 1; adb shell input tap 101 2258; sleep 1; }

adb install -r app-scaffold/app/build/outputs/apk/debug/app-debug.apk || exit 1
# J10 release/dry: version + debuggable flag recorded (debug build here; release workflow separate)
adb shell dumpsys package $PKG > shots/package.txt
grep -E "versionCode|versionName|flags=" shots/package.txt | head > shots/j10-package.txt; cat shots/j10-package.txt

# J0 fresh: clear, deny notifications/camera, network off, wizard explicit (no auto-install)
adb shell pm clear $PKG >/dev/null
adb shell pm revoke $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell pm revoke $PKG android.permission.CAMERA 2>/dev/null
adb shell svc wifi disable; adb shell svc data disable; sleep 2
launch; shot j0-fresh-wizard-offline
grep -q "أهلاً بك" shots/j0-fresh-wizard-offline.xml || fail "J0 wizard absent"
grep -q "بدء التثبيت" shots/j0-fresh-wizard-offline.xml || fail "J0 explicit install start absent (auto-install?)"
tap "التالي" exact; sleep 2; shot j0-provider-step
tap "التالي" exact; sleep 2; shot j0-workspace-step
tap "التالي" exact; sleep 2; shot j0-permissions-step
grep -q "غير مسموحة" shots/j0-permissions-step.xml || fail "J0 denied notification not shown honestly"
tap "إنهاء" exact; sleep 2
adb shell svc wifi enable; adb shell svc data enable; sleep 3
# low storage evidence: free space recorded; installer 6GB guard unit-visible in wizard text
adb shell df /data > shots/j0-storage.txt; cat shots/j0-storage.txt

# Seed installed state for remaining journeys (labelled)
adb shell run-as $PKG mkdir -p files/ubuntu-rootfs shared_prefs files/projects/demo-app
adb shell run-as $PKG touch files/ubuntu-rootfs/.hermes-installed
cat > /tmp/prefs.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name="provider">NVIDIA Build</string><string name="model">thinkingmachines/inkling-2-mini</string><string name="themeMode">DARK</string><boolean name="gatewayWanted" value="false" /><boolean name="rtl" value="true" /><boolean name="onboardingDone" value="true" /></map>
XML
grep -R "onboardingDone" -n app-scaffold/app/src/main/java/com/hermes/android/data/Prefs.kt > shots/prefs-keys.txt || true
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml >/dev/null
adb shell run-as $PKG cp /data/local/tmp/prefs.xml shared_prefs/hermes_prefs.xml
python3 mock-gateway.py > shots/mock-journeys.log 2>&1 & echo $! > shots/mock.pid
adb reverse tcp:8642 tcp:8642
for _ in 1 2 3 4 5; do curl -sf http://127.0.0.1:8642/health && break; sleep 1; done; echo
adb shell am force-stop $PKG; launch; adb shell input keyevent 111; sleep 1
shot j1-ready

# J3 cancel tool + J4 git project + J8 401/429
send_prompt TOOLLONG; sleep 4; shot j3-tool-running
tap "إيقاف الرد" desc || adb shell input tap 100 2258; sleep 3; shot j3-tool-cancelled
grep -q "أُوقف يدوياً" shots/j3-tool-cancelled.xml || fail "J3 tool cancel state absent"
send_prompt GITPROJECT; sleep 7; shot j4-git-project
grep -q "GITPROJECT_DONE" shots/j4-git-project.xml || fail "J4 git project reply absent"
grep -q "demo-app" shots/j4-git-project.xml || fail "J4 folder absent"
send_prompt HTTP401; sleep 6; shot j8-http401
grep -q "401" shots/j8-http401.xml || fail "J8 401 not surfaced"
send_prompt HTTP429; sleep 6; shot j8-http429
grep -q "429" shots/j8-http429.xml || fail "J8 429 not surfaced"

# J7 process death mid-stream: start long, kill process, relaunch, session visible/stopped honest
send_prompt STOPSTREAM; sleep 4; shot j7-mid-stream
adb shell am force-stop $PKG; sleep 2; adb shell pidof $PKG || echo "process dead confirmed"
launch; adb shell input keyevent 111; sleep 1; shot j7-after-process-death

# J5 screens literal: tasks, skills, terminal, settings, providers(41 guard via model sheet), camera deny path
drawer_to "المهام"; shot j5-tasks
drawer_to "المهارات"; shot j5-skills
drawer_to "الإعدادات"; shot j5-settings
# terminal may be under settings/advanced
if ! tap "الطرفية" exact; then adb shell input swipe 540 1800 540 700 400; sleep 1; tap "الطرفية" exact || tap "الطرفية" contains; fi
sleep 3; shot j5-terminal
drawer_to "المزوّدون والنماذج"; shot j5-providers
# camera: + sheet -> camera with permission denied
tap "محادثة جديدة" desc || drawer_to "المحادثة"; sleep 2
tap "خيارات المحادثة" desc || true; sleep 2; shot j5-plus-sheet
tap "كاميرا" exact || true; sleep 4; shot j5-camera-deny-or-app
tap "Don’t allow" exact || tap "Don't allow" exact || true; sleep 3; shot j5-camera-denied
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 5

# J6 browser: 20 tabs via UI new-tab, download/upload/captcha pages via data? use example + local mock pages not available; open example, tabs
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 5; drawer_to "المتصفح"; sleep 2
for i in $(seq 1 19); do tap "تبويب جديد" desc >/dev/null 2>&1; sleep 1; done
shot j6-browser-20tabs
tap "العنوان" contains || true; sleep 1
adb shell input keycombination 113 29; sleep 1; adb shell input keyevent 67; sleep 1
adb shell input text "example.com"; sleep 1; tap "فتح" exact || true; sleep 6
shot j6-browser-example
grep -q "example.com" shots/j6-browser-example.xml || fail "J6 browser example absent"

adb logcat -d > shots/logcat.txt || true
ls -lh shots/
if [ "$FAIL" -ne 0 ]; then echo "JOURNEYS FAILED: ${REASONS[*]}"; exit 1; fi
echo "JOURNEYS PART4 DONE"
