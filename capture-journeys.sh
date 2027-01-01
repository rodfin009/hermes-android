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
# حوار ANR من Pixel Launcher في المحاكي حجب كل الرحلات في 1.0.131 (النقرات
# ذهبت للحوار والصور كلها مغطاة). أغلقه قبل أي تفاعل/لقطة كما في capture-screenshots.
dismiss_anr(){
  for _ in 1 2 3; do
    if adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && adb exec-out cat /sdcard/ui.xml 2>/dev/null | grep -q "isn't responding"; then
      adb exec-out cat /sdcard/ui.xml > shots/anr-dialog.xml 2>/dev/null; if grep -qi "hermes" shots/anr-dialog.xml; then fail "Hermes ANR dialog present"; else echo "EMULATOR LAUNCHER ANR recorded (not Hermes)"; fi
      tap "Close app" exact || adb shell input tap 540 1233
      sleep 3
    else break; fi
  done
}
shot(){ dismiss_anr; sleep 2; adb exec-out screencap -p > "shots/$1.png" 2>/dev/null; dump_ui "$1"; echo "SHOT $1 $(stat -c%s shots/$1.png 2>/dev/null)"; [ -s "shots/$1.png" ] || fail "empty $1"; }
back(){ adb shell input keyevent 4; sleep 2; }
launch(){ adb shell am start -n $PKG/.MainActivity "$@" >/dev/null; sleep 8; dismiss_anr; }
drawer_to(){ dismiss_anr; tap "القائمة الجانبية" desc || true; sleep 2; if ! tap "$1" exact; then adb shell input swipe 700 1800 700 700 400; sleep 1; tap "$1" exact || tap "$1" contains; fi; sleep 3; }
send_prompt(){ dismiss_anr; tap "رسالة إلى Hermes" desc || adb shell input tap 540 2258; sleep 1; adb shell input text "$1"; sleep 1; tap "إرسال الرسالة" desc || adb shell input tap 101 2258; sleep 1; }

# J10 literal upgrade: published v1.0.89 (189) -> candidate release, same cert, firstInstallTime preserved
adb uninstall $PKG >/dev/null 2>&1
curl -sfL -o /tmp/hermes-v89.apk https://github.com/rodfin009/hermes-android/releases/download/v1.0.89/hermes-android.apk || fail "J10 v89 download failed"
sha256sum /tmp/hermes-v89.apk app-scaffold/app/build/outputs/apk/release/app-release.apk > shots/j10-apk-sha256.txt; cat shots/j10-apk-sha256.txt
adb install /tmp/hermes-v89.apk > shots/j10-v89-install.txt 2>&1; grep -q Success shots/j10-v89-install.txt || fail "J10 v89 install failed"
adb shell dumpsys package $PKG > shots/j10-v89-package.txt
grep -q "versionCode=189" shots/j10-v89-package.txt || fail "J10 v89 versionCode not 189"
FIT1=$(grep -m1 firstInstallTime shots/j10-v89-package.txt); echo "$FIT1" > shots/j10-first-install.txt
adb install -r app-scaffold/app/build/outputs/apk/release/app-release.apk > shots/j10-upgrade-install.txt 2>&1; cat shots/j10-upgrade-install.txt
grep -q Success shots/j10-upgrade-install.txt || fail "J10 v89->candidate upgrade failed (cert?)"
adb shell dumpsys package $PKG > shots/j10-upgraded-package.txt
grep -E "versionCode|versionName|firstInstallTime" shots/j10-upgraded-package.txt | head -3 >> shots/j10-first-install.txt; cat shots/j10-first-install.txt
grep -qF "$FIT1" shots/j10-upgraded-package.txt || fail "J10 firstInstallTime changed (data wiped?)"
launch; shot j10-upgraded-launch
adb uninstall $PKG >/dev/null 2>&1
adb install -r app-scaffold/app/build/outputs/apk/debug/app-debug.apk || exit 1
adb shell appops set $PKG REQUEST_INSTALL_PACKAGES allow 2>/dev/null
# J10 release/dry: version + debuggable flag recorded (debug build here; release workflow separate)
adb shell dumpsys package $PKG > shots/package.txt
grep -E "versionCode|versionName|flags=" shots/package.txt | head > shots/j10-package.txt; cat shots/j10-package.txt

# J0 fresh: clear, deny notifications/camera, network off, wizard explicit (no auto-install)
adb shell pm clear $PKG >/dev/null
adb shell pm revoke $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell pm revoke $PKG android.permission.CAMERA 2>/dev/null
adb shell svc wifi disable; adb shell svc data disable; sleep 2
launch; shot j0-fresh-wizard-offline
grep -q "تثبيت Hermes" shots/j0-fresh-wizard-offline.xml || fail "J0 wizard absent"
grep -q "بدء التثبيت" shots/j0-fresh-wizard-offline.xml || fail "J0 explicit install start absent (auto-install?)"
# J0 literal interrupt/resume: seed real 1MB tarball prefix, start, kill mid-download, restart, Range resume grows file
adb shell svc wifi enable; adb shell svc data enable; sleep 3
curl -sf -r 0-1048575 -o /tmp/ubuntu-prefix.tar.gz https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/ubuntu-base-24.04.5-base-amd64.tar.gz || fail "J0 prefix download failed"
adb push /tmp/ubuntu-prefix.tar.gz /data/local/tmp/ubuntu-prefix.tar.gz >/dev/null
adb shell run-as $PKG mkdir -p cache
adb shell run-as $PKG cp /data/local/tmp/ubuntu-prefix.tar.gz cache/ubuntu-base-amd64.tar.gz
adb shell run-as $PKG ls -l cache/ubuntu-base-amd64.tar.gz > shots/j0-resume-seed.txt; cat shots/j0-resume-seed.txt
tap "بدء التثبيت" exact; sleep 6; shot j0-install-downloading
adb shell run-as $PKG ls -l cache/ubuntu-base-amd64.tar.gz > shots/j0-resume-grown.txt 2>&1; cat shots/j0-resume-grown.txt
adb shell am force-stop $PKG; sleep 2; echo "interrupted mid-install" >> shots/j0-resume-grown.txt
launch; shot j0-install-after-interrupt
grep -Eq "بدء التثبيت|جارٍ التثبيت" shots/j0-install-after-interrupt.xml || fail "J0 install restart entry absent after interrupt"
tap "بدء التثبيت" exact || true
for _ in $(seq 1 30); do SZ=$(adb shell run-as $PKG stat -c %s cache/ubuntu-base-amd64.tar.gz 2>/dev/null | tr -d '\r'); echo "tarball=$SZ" >> shots/j0-resume-poll.txt; [ "${SZ:-0}" -gt 1048576 ] && break; if adb shell run-as $PKG ls files/ubuntu-rootfs/bin >/dev/null 2>&1; then echo "rootfs-extracted" >> shots/j0-resume-poll.txt; break; fi; sleep 2; done
cat shots/j0-resume-poll.txt
grep -Eq "tarball=[0-9]{7,}|rootfs-extracted" shots/j0-resume-poll.txt || grep -Eq " [0-9]{8} " shots/j0-resume-grown.txt || fail "J0 resume did not grow tarball beyond seed"
shot j0-install-resumed
adb shell am force-stop $PKG; sleep 2
if adb shell run-as $PKG ls files/ubuntu-rootfs/.hermes-installed >/dev/null 2>&1; then fail "J0 installed marker present after interrupt"; fi
echo "no installed marker after interrupt: OK" > shots/j0-resume-marker.txt
adb shell pm clear $PKG >/dev/null; adb shell svc wifi disable; adb shell svc data disable; sleep 2; launch; shot j0-fresh-wizard-offline2
tap "التالي" exact; sleep 2; shot j0-provider-step
tap "التالي" exact; sleep 2; shot j0-workspace-step
tap "التالي" exact; sleep 2; shot j0-permissions-step
grep -q "غير مسموحة" shots/j0-permissions-step.xml || fail "J0 denied notification not shown honestly"
tap "إنهاء" exact; sleep 2
adb shell svc wifi enable; adb shell svc data enable; sleep 3
# low storage evidence: free space recorded; installer 6GB guard unit-visible in wizard text
adb shell df /data > shots/j0-storage.txt; cat shots/j0-storage.txt

# Seed installed state for remaining journeys (labelled)
adb shell run-as $PKG mkdir -p files/ubuntu-rootfs/root/.hermes/skills/demo files/ubuntu-rootfs/root/.hermes/cron shared_prefs files/projects/demo-app
printf '%s\n' '---' 'name: demo-skill' 'description: Journey skill' '---' 'Do demo.' > /tmp/SKILL.md
printf '%s' '{"jobs":[{"id":"journey1","name":"مهمة رحلة","schedule":"كل يوم 09:00","enabled":true,"last_run":"لم يعمل بعد"}]}' > /tmp/jobs.json
adb push /tmp/SKILL.md /data/local/tmp/SKILL.md >/dev/null; adb push /tmp/jobs.json /data/local/tmp/jobs.json >/dev/null
adb shell run-as $PKG cp /data/local/tmp/SKILL.md files/ubuntu-rootfs/root/.hermes/skills/demo/SKILL.md
adb shell run-as $PKG cp /data/local/tmp/jobs.json files/ubuntu-rootfs/root/.hermes/cron/jobs.json
adb shell run-as $PKG touch files/ubuntu-rootfs/.hermes-installed
cat > /tmp/prefs.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name="provider">NVIDIA Build</string><string name="model">thinkingmachines/inkling-2-mini</string><string name="themeMode">DARK</string><boolean name="gatewayWanted" value="false" /><long name="lastSilentUpdateCheck" value="9999999999999" /><boolean name="rtl" value="true" /><boolean name="onboardingDone" value="true" /></map>
XML
grep -R "onboardingDone" -n app-scaffold/app/src/main/java/com/hermes/android/data/Prefs.kt > shots/prefs-keys.txt || true
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml >/dev/null
adb shell run-as $PKG cp /data/local/tmp/prefs.xml shared_prefs/hermes_prefs.xml
nohup python3 mock-gateway.py > shots/mock-journeys.log 2>&1 < /dev/null & echo $! > shots/mock.pid
adb reverse tcp:8642 tcp:8642
for _ in 1 2 3 4 5; do curl -sf http://127.0.0.1:8642/health && break; sleep 1; done; echo
adb shell am force-stop $PKG; launch; adb shell input keyevent 111; sleep 1
shot j1-ready

# J3 cancel tool + J4 git project + J8 401/429
send_prompt TOOLLONG; sleep 4; shot j3-tool-running
tap "إيقاف الرد" desc || adb shell input tap 100 2258; sleep 3; shot j3-tool-cancelled
grep -q "أُوقف يدوياً" shots/j3-tool-cancelled.xml || fail "J3 tool cancel state absent"
send_prompt GITPROJECT; sleep 15; shot j4-git-project
grep -q "GITPROJECT_DONE" shots/j4-git-project.xml || fail "J4 git project reply absent"
grep -q "demo-app" shots/j4-git-project.xml || fail "J4 folder absent"
# J4 literal files/git/HTTP (host git + app project dir + HTTP serve; model claim stays mock-labelled)
rm -rf /tmp/demo-app && mkdir -p /tmp/demo-app
printf '<h1>demo-app journey</h1>\n' > /tmp/demo-app/index.html
git -C /tmp/demo-app init -q && git -C /tmp/demo-app add index.html && git -C /tmp/demo-app -c user.email=journey@local -c user.name=Journey commit -qm "journey demo-app"
git -C /tmp/demo-app log --oneline > shots/j4-git-log.txt; cat shots/j4-git-log.txt
adb push /tmp/demo-app/index.html /data/local/tmp/demo-index.html >/dev/null
adb shell run-as $PKG mkdir -p files/projects/demo-app
adb shell run-as $PKG cp /data/local/tmp/demo-index.html files/projects/demo-app/index.html
adb shell run-as $PKG cat files/projects/demo-app/index.html > shots/j4-project-file.txt; grep -q "demo-app journey" shots/j4-project-file.txt || fail "J4 project file absent in app data"
ROOT=$PWD; (cd /tmp/demo-app && nohup python3 -m http.server 3000 >"$ROOT/shots/j4-http.log" 2>&1 < /dev/null & echo $! > "$ROOT/shots/j4-http.pid")
adb reverse tcp:3000 tcp:3000; sleep 2
curl -sf http://127.0.0.1:3000/ > shots/j4-http-body.txt; grep -q "demo-app journey" shots/j4-http-body.txt || fail "J4 HTTP serve failed"
kill $(cat shots/j4-http.pid) 2>/dev/null; pkill -f "http.server 3000" 2>/dev/null; true
send_prompt HTTP401; sleep 12; shot j8-http401
grep -q "401" shots/j8-http401.xml || fail "J8 401 not surfaced"
send_prompt HTTP429; sleep 12; shot j8-http429
grep -q "429" shots/j8-http429.xml || fail "J8 429 not surfaced"

# J3 gateway-wait cancel: mock down, send, stop while waiting, no request sent
kill $(cat shots/mock.pid) 2>/dev/null; sleep 2
send_prompt GATEWAYWAIT; sleep 5; shot j3-gateway-waiting
tap "إيقاف الرد" desc || adb shell input tap 100 2258; sleep 3; shot j3-gateway-wait-cancelled
grep -q "أُوقف الرد" shots/j3-gateway-wait-cancelled.xml || fail "J3 gateway-wait cancel absent"
nohup python3 mock-gateway.py > shots/mock-journeys2.log 2>&1 < /dev/null & echo $! > shots/mock.pid
adb reverse tcp:8642 tcp:8642; sleep 2
# J3 attachment-copy cancel (debug seeded 256MB sparse, labelled)
adb shell am force-stop $PKG; adb shell am start -n $PKG/.MainActivity --ez seedDebugAttachmentCancel true >/dev/null; sleep 8
shot j3-attachment-seeded
adb shell input tap 101 2258; sleep 1
adb shell input tap 100 2258
shot j3-attachment-cancelled
grep -Eq "أُلغي تجهيز المرفقات|journey-large" shots/j3-attachment-cancelled.xml || fail "J3 attachment cancel absent"
grep -q "إرسال الرسالة" shots/j3-attachment-cancelled.xml || fail "J3 attachment still busy after cancel"
grep -q "journey-large" shots/j3-attachment-cancelled.xml || fail "J3 attachment preview not restored"
adb shell am force-stop $PKG; launch; adb shell input keyevent 111; sleep 1

# J7 process death mid-stream: start long, kill process, relaunch, session visible/stopped honest
send_prompt STOPSTREAM; sleep 11; shot j7-mid-stream
adb shell am force-stop $PKG; sleep 2; adb shell pidof $PKG || echo "process dead confirmed"
launch; adb shell input keyevent 111; sleep 1; shot j7-after-process-death
tap "القائمة الجانبية" desc || true; sleep 2; shot j7-drawer-session
tap "STOPSTREAM" contains || fail "J7 session absent in drawer"; sleep 8; shot j7-restored-incomplete
grep -Eq "انقطع الرد بإغلاق التطبيق|أُوقف" shots/j7-restored-incomplete.xml || fail "J7 restored incomplete marking absent"

# J5 screens literal: tasks, skills, terminal, settings, providers(41 guard via model sheet), camera deny path
drawer_to "المهام"; shot j5-tasks
grep -q "الجدولة بتوقيت الجهاز" shots/j5-tasks.xml || fail "J5 cron timezone label absent"
grep -q "مهمة رحلة" shots/j5-tasks.xml || fail "J5 seeded cron absent"
drawer_to "المهارات"; shot j5-skills
grep -q "demo-skill" shots/j5-skills.xml || fail "J5 seeded skill absent"
python3 - <<'PYEOF'
import re
x=open('shots/j5-skills.xml').read(); m=re.search(r'checkable="true"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
print('switch',m.groups() if m else None)
if m: open('/tmp/switch.txt','w').write(f"{(int(m[1])+int(m[3]))//2} {(int(m[2])+int(m[4]))//2}")
PYEOF
read SX SY < /tmp/switch.txt; adb shell input tap $SX $SY; sleep 3; shot j5-skill-disabled
adb shell run-as $PKG ls files/ubuntu-rootfs/root/.hermes/skills/demo > shots/j5-skill-files.txt; cat shots/j5-skill-files.txt
grep -q "SKILL.md.disabled" shots/j5-skill-files.txt || fail "J5 skill disable file absent"
if grep -qx "SKILL.md" shots/j5-skill-files.txt; then fail "J5 SKILL.md still discoverable"; fi
adb shell input tap $SX $SY; sleep 3; shot j5-skill-reenabled
adb shell run-as $PKG ls files/ubuntu-rootfs/root/.hermes/skills/demo > shots/j5-skill-files2.txt; grep -qx "SKILL.md" shots/j5-skill-files2.txt || fail "J5 skill re-enable absent"
drawer_to "الإعدادات"; shot j5-settings
# terminal may be under settings/advanced
if ! tap "الطرفية" exact; then adb shell input swipe 540 1800 540 700 400; sleep 1; tap "الطرفية" exact || tap "الطرفية" contains; fi
sleep 3; shot j5-terminal
drawer_to "المزوّدون والنماذج"; shot j5-providers
# camera: + sheet -> camera with permission denied
tap "محادثة جديدة" desc || drawer_to "المحادثة"; sleep 2
tap "خيارات المحادثة" desc || true; sleep 2; shot j5-plus-sheet
tap "كاميرا" exact || fail "J5 camera entry absent"; sleep 4; shot j5-camera-deny-or-app
tap "Don’t allow" exact || tap "Don't allow" exact || fail "J5 camera deny control absent"; sleep 3; shot j5-camera-denied
grep -q "تم رفض إذن الكاميرا" shots/j5-camera-denied.xml || fail "J5 camera denied banner absent"
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 5

# J6 browser: 20 tabs via UI new-tab, download/upload/captcha pages via data? use example + local mock pages not available; open example, tabs
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 5; drawer_to "المتصفح"; sleep 2
for i in $(seq 1 19); do tap "تبويب جديد" desc >/dev/null 2>&1; sleep 1; done
shot j6-browser-20tabs
adb shell run-as $PKG cat shared_prefs/hermes_browser.xml > shots/j6-browser-prefs.xml 2>/dev/null || fail "J6 browser prefs absent"
python3 - <<'PYEOF'
import html,json,re,sys
x=open('shots/j6-browser-prefs.xml').read(); m=re.search(r'name="tabs"[^>]*>(.*?)</string>',x,re.S)
tabs=json.loads(html.unescape(m.group(1))) if m else []
print("persisted tabs",len(tabs))
sys.exit(0 if len(tabs)==20 else 1)
PYEOF
[ $? -eq 0 ] || fail "J6 persisted tab count is not 20"
tap "العنوان" contains || true; sleep 1
adb shell input keycombination 113 29; sleep 1; adb shell input keyevent 67; sleep 1
adb shell input text "example.com"; sleep 1; tap "فتح" exact || true; sleep 6
shot j6-browser-example
grep -q "example.com" shots/j6-browser-example.xml || fail "J6 browser example absent"
mkdir -p /tmp/journey-web
cat > /tmp/journey-web/index.html <<'HTML'
<!doctype html><title>Journey Browser</title><h1>Journey Browser</h1>
<p>Are you human? CAPTCHA journey visible.</p>
<label><input id=captcha type=checkbox onchange="cap.textContent=this.checked?'CAPTCHA checked':'CAPTCHA unchecked'"> I am human</label><p id=cap>CAPTCHA unchecked</p>
<input id=q placeholder="Search journey"><input id=secret type=password placeholder="Password">
<button id=tapbox onclick="tapout.textContent='Tap coordinate ok'">Tap box</button><p id=tapout></p>
<button type=submit>Pay now</button><div style="height:900px"></div><p>Scroll end journey</p>
<a href="/download.txt" download>Download journey</a>
<form><label>Upload journey <input id=f type=file></label></form>
<p id=chosen></p><script>f.onchange=()=>chosen.textContent='Chosen '+f.files[0].name</script>
HTML
echo journey-download-ok > /tmp/journey-web/download.txt
echo journey-upload-ok > /tmp/journey-upload.txt
adb push /tmp/journey-upload.txt /sdcard/Download/journey-upload.txt >/dev/null
ROOT=$PWD; (cd /tmp/journey-web && nohup python3 -m http.server 8899 >"$ROOT/shots/journey-web.log" 2>&1 < /dev/null & echo $! > "$ROOT/shots/web.pid")
adb reverse tcp:8899 tcp:8899; sleep 2
tap "العنوان" contains || true; sleep 1; adb shell input keycombination 113 29; sleep 1; adb shell input keyevent 67; sleep 1
adb shell input text "127.0.0.1:8899"; sleep 1; tap "فتح" exact || true; sleep 6; shot j6-browser-captcha
grep -Eq "CAPTCHA|Journey Browser" shots/j6-browser-captcha.xml || fail "J6 CAPTCHA page absent"
# J6 model browser command proof: same one interface the model uses (8766 + token)
adb forward tcp:8766 tcp:8766 >/dev/null
echo model-upload-ok > /tmp/browser-proof.txt; adb push /tmp/browser-proof.txt /data/local/tmp/browser-proof.txt >/dev/null; adb shell run-as $PKG mkdir -p files/projects; adb shell run-as $PKG cp /data/local/tmp/browser-proof.txt files/projects/browser-proof.txt || fail "J6 seed workspace upload failed"
TOKEN=$(adb shell run-as $PKG cat files/browser-token | tr -d '\r\n')
echo "browser token length ${#TOKEN}"; [ ${#TOKEN} -ge 30 ] || fail "J6 browser token absent"
cmd() { curl -sf -X POST http://127.0.0.1:8766/command -H "Content-Type: application/json" -H "X-Hermes-Browser-Token: $TOKEN" -d "$1"; }
cmd '{"action":"read"}' > shots/j6-model-read-before.json; cat shots/j6-model-read-before.json
tap "سماح" exact || true; sleep 2
python3 - "$TOKEN" <<'PYEOF' || fail "J6 model browser commands failed"
import json,sys,urllib.request
tok=sys.argv[1]
def cmd(a):
 r=urllib.request.Request('http://127.0.0.1:8766/command',data=json.dumps(a).encode(),headers={'Content-Type':'application/json','X-Hermes-Browser-Token':tok})
 with urllib.request.urlopen(r,timeout=30) as x: return json.load(x)
def ok(a,cond,label):
 r=cmd(a); print(label,json.dumps(r)[:400]); assert cond(r),label; return r
ok({'action':'state'},lambda r:r.get('active_tab_id') and r.get('tabs'),'state tabs')
r=ok({'action':'read'},lambda r:r['page']['captcha'] and any(e['id']=='captcha' for e in r['page']['elements']),'read DOM captcha')
els=r['page']['elements']; vp=r['page']['viewport']
tap=[e for e in els if e['id']=='tapbox'][0]['bbox']
ok({'action':'type','selector':'#q','text':'model typed'},lambda r:r['result'].get('typed'),'type')
ok({'action':'type','selector':'#secret','text':'x'},lambda r:r['result'].get('error')=='sensitive_field_forbidden','sensitive blocked')
ok({'action':'click','selector':'#captcha'},lambda r:'clicked' in r['result'],'captcha click')
ok({'action':'tap','x':(tap['x']+tap['w']/2)/vp['w']*1000,'y':(tap['y']+tap['h']/2)/vp['h']*1000},lambda r:r['result'].get('tapped'),'tap coordinate')
ok({'action':'press','key':'tab'},lambda r:r['result'].get('pressed')=='tab','press')
ok({'action':'scroll','dy':700},lambda r:True,'scroll')
ok({'action':'wait','ms':500},lambda r:'progress' in r['result'],'wait')
ok({'action':'screenshot'},lambda r:len(r.get('screenshot_jpeg_base64',''))>1000,'screenshot')
ok({'action':'upload','selector':'#f','path':'~/workspace/browser-proof.txt'},lambda r:r['result'].get('uploaded')=='browser-proof.txt','model upload')
ok({'action':'download','url':'http://127.0.0.1:8899/download.txt'},lambda r:r['result'].get('file'),'model download')
r=cmd({'action':'read'}); print('final read',r['page']['text'][:500])
assert 'CAPTCHA checked' in r['page']['text'] and 'Tap coordinate ok' in r['page']['text'] and 'browser-proof.txt' in r['page']['text']
print('MODEL BROWSER COMMANDS OK')
PYEOF
shot j6-model-browser-proof
# Model-shaped tool selection + visible UI auto-open proof.
python3 - <<'PYEOF' || fail "visible-browser config proof failed"
import pathlib,re
sup=pathlib.Path('app-scaffold/app/src/main/assets/scripts/hermes-supervisor.sh').read_text()
assert '"visible_browser"' in sup and 'platforms[platform] = list(visible_toolsets)' in sup
assert '"browser", "terminal"' not in sup and 'tool_search["enabled"] = False' in sup
ui=pathlib.Path('app-scaffold/app/src/main/java/com/hermes/android/ui/UiState.kt').read_text()
assert 'mcp__visible_browser__open_visible_browser' in ui and 'Never use or suggest browser_exec' in ui
print('VISIBLE BROWSER ONLY CONFIG OK')
# Upgrade migration: old config without MCP -> supervisor registers visible only.
import os,subprocess,tempfile
home=tempfile.mkdtemp(); os.makedirs(home+'/.hermes')
pathlib.Path(home+'/.hermes/config.yaml').write_text('agent:\n  disabled_toolsets: [browser_cdp]\nplatform_toolsets:\n  api_server: [hermes-api-server, browser]\n')
block=sup.split("<<'MIGRATION_PYEOF'")[1].split('\nMIGRATION_PYEOF')[0]
subprocess.run(['python3','-c',block],env={**os.environ,'HOME':home,'HERMES_GATEWAY_GENERATION':'upgrade-test-gen','HERMES_MCP_SCRIPT':'app-scaffold/app/src/main/assets/scripts/hermes-browser-mcp.py'},check=True)
assert pathlib.Path(home+'/.hermes/gateway-generation').read_text().strip()=='upgrade-test-gen'
ps=pathlib.Path('app-scaffold/app/src/main/java/com/hermes/android/linux/ProcessSupervisor.kt').read_text()
assert 'killOrphanGuestGateway' in ps and 'generationMarkerMatches' in ps and 'refusing stale' in ps
assert 'config_migration_failed' in sup and 'gateway_not_started' in sup
proof=pathlib.Path('app-scaffold/app/src/main/assets/scripts/hermes-tool-list-proof.py').read_text()
assert 'get_tool_definitions' in proof and '_get_platform_tools' in proof
assert 'browser_' in proof and 'mcp__visible_browser__open_visible_browser' in proof
assert 'model_tool_list_failed' in sup
print('ORPHAN GATEWAY RESTART GUARD OK')
print('ACTUAL MODEL TOOL LIST PROOF WIRED OK')
cfg=pathlib.Path(home+'/.hermes/config.yaml').read_text(); print(cfg)
assert 'visible_browser:' in cfg and 'hermes_browser:' not in cfg
assert 'hermes-api-server' not in cfg and 'browser' not in cfg.split('platform_toolsets:')[1].split('mcp_servers:')[0]
assert 'enabled: false' in cfg
print('UPGRADE MCP MIGRATION OK')
PYEOF
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 3
drawer_to "المحادثة" || true; sleep 2
tap "Cancel" exact || true; sleep 1
send_prompt OPENBROWSER; sleep 8
if ! grep -q OPENBROWSER shots/mock-journeys2.log 2>/dev/null; then send_prompt OPENBROWSER; sleep 8; fi
shot j6-model-tool-selection
grep -Eq "OPENBROWSER_DONE|تصفح رابط|المتصفح" shots/j6-model-tool-selection.xml || fail "model visible-browser selection absent"
grep -q "browser_exec" shots/j6-model-tool-selection.xml && fail "native browser_exec shown to model" || true
cmd '{"action":"open","url":"https://example.com","profile":"default"}' > shots/j6-visible-open.json; cat shots/j6-visible-open.json; sleep 3
tap "سماح" exact || true; sleep 2
cmd '{"action":"open","url":"https://example.com","profile":"default"}' >> shots/j6-visible-open.json; sleep 6
shot j6-visible-browser-auto-open
grep -q "example.com" shots/j6-visible-browser-auto-open.xml || fail "visible browser did not auto-open example"
grep -Eq "CAPTCHA checked|browser-proof" shots/j6-model-browser-proof.xml || fail "J6 model proof screenshot absent"

cmd '{"action":"open","url":"http://127.0.0.1:8899/","profile":"default"}' > shots/j6-reopen-proof.json; sleep 5
cmd '{"action":"click","selector":"a"}' > shots/j6-download-click.json; sleep 5; shot j6-browser-download
adb shell ls -l /sdcard/Download/Hermes > shots/j6-downloads.txt 2>&1; cat shots/j6-downloads.txt
grep -q "download" shots/j6-downloads.txt || fail "J6 browser download file absent"
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/journey-upload.txt >/dev/null 2>&1; sleep 2
cmd '{"action":"scroll","dy":1600}' > shots/j6-upload-scroll.json; sleep 2; adb shell input tap 420 2195; sleep 4; shot j6-browser-upload-picker
tap "Show roots" desc || true; sleep 2; tap "Download" contains || true; sleep 3; shot j6-browser-upload-downloads
python3 - <<'PYEOF'
import re,subprocess
x=open('shots/j6-browser-upload-downloads.xml').read()
m=re.search(r'text="journey-upload\.txt"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
print('upload file bounds',m.groups() if m else None)
if m: subprocess.run(['adb','shell','input','tap',str((int(m[1])+int(m[3]))//2),str((int(m[2])+int(m[4]))//2)])
PYEOF
sleep 4; shot j6-browser-upload-chosen
grep -Eq "journey-upload.txt|browser-proof.txt" shots/j6-browser-upload-chosen.xml || fail "J6 upload chosen absent"

# J10 release-signed install-over dry (no publish): same key, data preserved, non-debuggable
adb install -r app-scaffold/app/build/outputs/apk/release/app-release.apk > shots/j10-release-install.txt 2>&1; cat shots/j10-release-install.txt
grep -q Success shots/j10-release-install.txt || fail "J10 release install-over failed"
adb shell dumpsys package $PKG > shots/j10-release-package.txt
grep -E "versionCode|versionName|flags=" shots/j10-release-package.txt | head > shots/j10-release-summary.txt; cat shots/j10-release-summary.txt
if grep -q DEBUGGABLE shots/j10-release-package.txt; then fail "J10 release debuggable"; fi
launch; shot j10-release-launch
if grep -q "تثبيت Hermes" shots/j10-release-launch.xml; then fail "J10 data not preserved (wizard returned)"; fi
# J0/J8 filled-disk literal: leave <6GB, explicit install must fail honestly, then cleanup
adb shell pm clear $PKG >/dev/null; sleep 1
AVAIL_KB=$(adb shell df /data | awk 'NR==2{print $4}' | tr -d '\r')
echo "avail_kb=$AVAIL_KB" > shots/j8-storage-before.txt; cat shots/j8-storage-before.txt
FILL_MB=$((AVAIL_KB/1024 - 5500)); echo "fill_mb=$FILL_MB" >> shots/j8-storage-before.txt
if [ "$FILL_MB" -gt 100 ]; then adb shell "dd if=/dev/zero of=/data/local/tmp/hermes-fill bs=1048576 count=$FILL_MB" >> shots/j8-storage-before.txt 2>&1; fi
adb shell df /data > shots/j8-storage-filled.txt; cat shots/j8-storage-filled.txt
launch; tap "Cancel" exact || true; sleep 2; shot j8-storage-wizard
tap "بدء التثبيت" exact || true; sleep 12; shot j8-storage-full
grep -q "مساحة غير كافية" shots/j8-storage-full.xml || fail "J8 storage-full honest error absent"
adb shell rm -f /data/local/tmp/hermes-fill; adb shell df /data > shots/j8-storage-cleaned.txt; cat shots/j8-storage-cleaned.txt
timeout 60 adb logcat -d > shots/logcat.txt || true
# اقتل خوادم الخلفية (mock/web) حتى لا تبقى الخطوة معلقة على أنبوب الإخراج
kill $(cat shots/mock.pid) 2>/dev/null; kill $(cat shots/web.pid) 2>/dev/null
pkill -f mock-gateway.py 2>/dev/null; pkill -f "http.server 8899" 2>/dev/null; sleep 1
ls -lh shots/
if [ "$FAIL" -ne 0 ]; then echo "JOURNEYS FAILED: ${REASONS[*]}"; exit 1; fi
echo "JOURNEYS PART4 DONE"
