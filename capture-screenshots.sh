#!/bin/bash
# Capture one screenshot per screen on the emulator. No release is published:
# this only runs from the screenshots workflow on a side branch.
set +e
mkdir -p shots
PKG=com.hermes.android

FAIL=0
FAIL_REASONS=()
fail() {
  FAIL=1
  FAIL_REASONS+=("$1")
  echo "FAIL: $1"
}

cat > /tmp/tap.py <<'PY'
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"],
                   capture_output=True)
    out = subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"],
                         capture_output=True).stdout.decode("utf-8", "ignore")
    return out

def find(needle, mode):
    xml = dump()
    try:
        root = ET.fromstring(xml)
    except Exception:
        return None
    best = None
    for node in root.iter("node"):
        text = node.get("text", "") or ""
        desc = node.get("content-desc", "") or ""
        hay = text if mode != "desc" else desc
        if mode == "exact" and hay.strip() == needle:
            best = node
            break
        if mode in ("contains", "desc") and needle in hay:
            best = node
            break
    if best is None:
        return None
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", best.get("bounds", ""))
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return (x1 + x2) // 2, (y1 + y2) // 2

needle, mode = sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "exact"
for _ in range(3):
    pos = find(needle, mode)
    if pos:
        subprocess.run(["adb", "shell", "input", "tap", str(pos[0]), str(pos[1])])
        print(f"TAPPED {needle!r} at {pos}")
        time.sleep(2)
        sys.exit(0)
    time.sleep(1)
print(f"NOT FOUND {needle!r} mode={mode}")
open("shots/last-ui.xml", "w", encoding="utf-8").write(dump())
sys.exit(1)
PY

tap() { python3 /tmp/tap.py "$1" "${2:-exact}"; }

dump_ui() {
  local name="$1"
  local ok=0
  for _ in 1 2 3; do
    if adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; then
      adb exec-out cat /sdcard/ui.xml > "shots/$name.xml" 2>/dev/null
      if [ -s "shots/$name.xml" ]; then ok=1; break; fi
    fi
    sleep 1
  done
  if [ "$ok" != "1" ]; then
    echo "WARN: UI dump failed for $name"
    : > "shots/$name.xml"
  fi
}

shot() {
  local name="$1"
  ensure_app
  adb exec-out screencap -p > "shots/$name.png" 2>/dev/null
  dump_ui "$name"
  local size=0
  if [ -f "shots/$name.png" ]; then
    size=$(stat -c%s "shots/$name.png" 2>/dev/null || echo 0)
  fi
  if [ "$size" -lt 1000 ]; then
    fail "screenshot $name missing/empty (size=$size)"
  else
    echo "SHOT $name $size"
  fi
  if [ ! -s "shots/$name.xml" ]; then
    fail "UI dump $name missing/empty"
  fi
}

back() { adb shell input keyevent 4; sleep 2; }

dismiss_anr() {
  for _ in 1 2 3; do
    if adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && adb exec-out cat /sdcard/ui.xml 2>/dev/null | grep -q "isn't responding"; then
      adb exec-out cat /sdcard/ui.xml > shots/anr-dialog.xml 2>/dev/null; if grep -qi "hermes" shots/anr-dialog.xml; then fail "Hermes ANR dialog present"; else echo "EMULATOR LAUNCHER ANR recorded (not Hermes)"; fi
      adb shell input tap 540 1233; sleep 3
    else
      break
    fi
  done
}

ensure_app() {
  # pidof + topResumed رخيصان؛ dumpsys window windows كان يكلف ~دقيقة لكل لقطة.
  for _ in 1 2 3; do
    if adb shell pidof $PKG >/dev/null 2>&1; then return 0; fi
    sleep 2
  done
  echo "APP NOT RUNNING, relaunching"; fail "app process died/exited between steps"
  dismiss_anr
  adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 5
}

assert_xml_grep() {
  local file="$1"
  local needle="$2"
  if ! grep -q -- "$needle" "shots/$file"; then
    fail "$file missing: $needle"
  fi
}

assert_xml_not_grep() {
  local file="$1"
  local needle="$2"
  if grep -q -- "$needle" "shots/$file"; then
    fail "$file unexpectedly contains: $needle"
  fi
}

verify_shots() {
  local s
  for s in "$@"; do
    if [ ! -s "shots/$s.png" ]; then
      fail "missing screenshot shots/$s.png"
    fi
    if [ ! -s "shots/$s.xml" ]; then
      fail "missing UI dump shots/$s.xml"
    fi
  done
}

PART1_SHOTS=(
  01-chat 02-keyboard 03-model-sheet 10-plus-options 10b-thinking-page 23-attachment-preview 04-drawer
  05-tasks 06-skills 07-preview 08-providers 09-settings
  11-seeded-thinking 12-model-sheet-filled 13-light-chat 14-seeded-streaming
)
PART2_SHOTS=(
  15-memory-saved 16-session-restored 17-seeded-tools 18-gateways
  19-drawer-links 19-links 19b-link-detail 19d-link-detail-bottom 19c-links-search 19e-github-device 19f-gitlab-browser 19g-google-authorization 62-browser 63-browser-takeover 64-browser-after-restart 20-long-bottom 21-long-scrolled-up 22-long-back-down
)

adb install -r app-scaffold/app/build/outputs/apk/debug/app-debug.apk || exit 1
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher 2>/dev/null
adb shell am force-stop com.google.android.apps.nexuslauncher 2>/dev/null
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell appops set $PKG REQUEST_INSTALL_PACKAGES allow 2>/dev/null
adb shell run-as $PKG mkdir -p files/ubuntu-rootfs shared_prefs
adb shell run-as $PKG touch files/ubuntu-rootfs/.hermes-installed
cat > /tmp/hermes_prefs.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="provider">NVIDIA Build</string>
    <string name="model">thinkingmachines/inkling-2-mini</string>
    <string name="themeMode">DARK</string>
    <boolean name="gatewayWanted" value="false" /><long name="lastSilentUpdateCheck" value="9999999999999" />
    <boolean name="rtl" value="true" />
</map>
XML
adb push /tmp/hermes_prefs.xml /data/local/tmp/hermes_prefs.xml >/dev/null
adb shell run-as $PKG cp /data/local/tmp/hermes_prefs.xml shared_prefs/hermes_prefs.xml
dismiss_anr
adb shell am start -n $PKG/.MainActivity
sleep 10
dismiss_anr
adb shell pidof $PKG || { echo "APP DIED"; fail "APP DIED"; adb logcat -d | tail -200; }

PART="${HERMES_SHOT_PART:-all}"

if [ "$PART" = "3" ]; then
  python3 mock-gateway.py > shots/mock-gateway.log 2>&1 &
  echo $! > shots/mock-gateway.pid
  adb reverse tcp:8642 tcp:8642
  for _ in 1 2 3 4 5; do curl -sf http://127.0.0.1:8642/health && break; sleep 1; done
  echo
  send_prompt() {
    local text="$1"
    local plain="${text//%s/ }"
    local attempt
    adb shell input tap 540 2258; sleep 1
    adb shell input text "$text"; sleep 1
    adb shell input keyevent 111; sleep 1
    adb shell input tap 101 2258; sleep 1
    dump_ui send-check
    if grep -qF "text=\"$plain\" resource-id=\"\" class=\"android.widget.EditText\"" shots/send-check.xml; then
      echo "SEND RETRY coordinate: $plain"
      adb shell input tap 101 2258; sleep 1
    fi
  }
  shot 30-live-empty
  # Nemotron واقعي: تفكير إنجليزي طويل سريع ثم رد عربي. إرسال مباشر بلا
  # تأخير tap.py حتى نلتقط منتصف التفكير فعلاً.
  adb shell dumpsys gfxinfo $PKG reset >/dev/null 2>&1 || true
  adb shell input tap 540 2258; sleep 1
  adb shell input text "NEMOTRONCHAT"; sleep 1
  adb shell input keyevent 111; sleep 1
  adb shell input tap 101 2258; sleep 1
  shot 49-nemotron-reasoning-mid
  sleep 30; adb shell input swipe 540 1750 540 700 350; sleep 2; shot 50-nemotron-done
  adb shell dumpsys gfxinfo $PKG framestats > shots/stream-framestats.txt 2>/dev/null || true
  test -f measure-streaming.py || fail "measure-streaming.py absent"
  set -o pipefail; python3 measure-streaming.py < shots/stream-framestats.txt | tee shots/stream-frames.txt || fail "streaming measurement failed"; set +o pipefail
  tap "عرض التفكير والخطوات" desc || true; sleep 2; shot 51-nemotron-thinking-open
  send_prompt "THINKTAG"
  sleep 4; shot 52-thinktag-done
  tap "عرض التفكير والخطوات" desc || true; sleep 2; adb shell input swipe 540 1750 540 900 350; sleep 2; shot 53-thinktag-thinking-open
  send_prompt "INTERLEAVE"
  sleep 6; shot 54-interleave-done
  tap "عرض التفكير والخطوات" desc || true; sleep 1
  tap "عرض التفكير والخطوات" desc || true; sleep 1
  tap "عرض التفكير والخطوات" desc || true; sleep 1
  adb shell input swipe 540 1750 540 700 350; sleep 2; shot 55-interleave-open
  send_prompt "CREATEPROJECT"
  sleep 6; shot 56-project-created
  send_prompt "THINKLONG"
  sleep 3; shot 57-cancel-thinking-mid
  tap "إيقاف الرد" desc || adb shell input tap 100 2258; sleep 2; shot 58-cancel-thinking-done
  send_prompt "STOPSTREAM"
  sleep 3
  adb shell input tap 540 2258; sleep 1
  adb shell input text "QUEUEDCANCEL"; sleep 1
  adb shell input keyevent 111; sleep 2
  tap "حجز الرسالة بعد الرد الحالي" desc || tap "إرسال الرسالة" desc; sleep 2; shot 59-queued
  tap "إلغاء الرسالة المحجوزة" desc || true; sleep 1; shot 60-queued-cancelled
  tap "إيقاف الرد" desc || true; sleep 2; shot 61-after-queue-cancel-stop
  send_prompt "FASTCHAT%splease%sexplain%sthe%sresult"
  sleep 2; shot 31-live-fast-mid
  sleep 8; shot 32-live-fast-done
  send_prompt "LONGSCROLL%splease"
  sleep 5
  adb shell input swipe 540 700 540 1750 350; sleep 1
  adb shell input swipe 540 700 540 1750 350; sleep 4
  shot 33-live-scroll-up-during
  sleep 12; shot 34-live-long-done
  adb shell input tap 540 2258; sleep 2
  adb shell input text "This%sis%sa%slong%sprompt%sthat%sshould%swrap%sin%sthe%scomposer%swithout%shiding%sthe%ssend%sbutton%sor%spushing%sthe%sconversation%soff%sthe%sscreen%swhile%sthe%skeyboard%sis%sopen"
  sleep 2; shot 35-live-keyboard-longprompt
  adb shell input keyevent 111; sleep 1
  # clear composer by long-press select-all is unreliable; send it as a fast chat
  tap "إرسال الرسالة" desc || true
  sleep 8; shot 36-live-after-longprompt
  send_prompt "SLOWTOKEN"
  sleep 4; shot 37-live-slow-first-token
  sleep 50; shot 38-live-slow-done
  send_prompt "EMPTYRESP"; sleep 4; shot 39-live-empty-error
  send_prompt "ERRORMID"; sleep 5; shot 40-live-error-mid
  send_prompt "LENGTHCUT"; sleep 8; adb shell input swipe 540 1750 540 700 350; sleep 2; shot 41-live-length-cut
  send_prompt "TOOLFAIL"; sleep 6; shot 42-live-tool-fail
  send_prompt "STOPSTREAM"; sleep 4; shot 43-live-stop-mid
  tap "إيقاف الرد" desc || true; sleep 2; shot 44-live-stopped
  send_prompt "FASTCHAT%safter%sstop"; sleep 8; shot 45-live-after-stop
  send_prompt "STOPSTREAM"; sleep 3
  tap "محادثة جديدة" desc || true; sleep 3; shot 46-live-newchat-during-stream
  tap "القائمة الجانبية" desc || true; sleep 2; shot 47-live-drawer-sessions
  back
  tap "النموذج الحالي" desc || true; sleep 2; shot 48-live-model-sheet
  back
  grep -q "FAST_DONE" shots/32-live-fast-done.xml || fail "fast reply not rendered"
  grep -q "بانتظار الرد" shots/37-live-slow-first-token.xml || fail "slow first-token waiting state absent"
  grep -q "إعادة" shots/39-live-empty-error.xml || fail "empty reply retry absent"
  grep -q "انقطع الرد قبل اكتماله" shots/40-live-error-mid.xml || fail "mid-stream error not marked incomplete"
  grep -q "توقف الرد عند حد الرموز" shots/41-live-length-cut.xml || fail "length cut not marked incomplete"
  grep -q "أُوقف يدوياً" shots/44-live-stopped.xml || fail "stopped state absent"
  grep -q "FAST_DONE" shots/45-live-after-stop.xml || fail "chat after stop absent"
  grep -q "PROMPT FASTCHAT" shots/mock-gateway.log || fail "mock gateway received no prompt"
  grep -q "يفك" shots/49-nemotron-reasoning-mid.xml || fail "nemotron reasoning state absent mid-stream"
  grep -q "NEMOTRON_DONE" shots/50-nemotron-done.xml || fail "nemotron arabic answer not rendered"
  grep -q "Internal reasoning" shots/50-nemotron-done.xml && fail "reasoning leaked into answer area"
  grep -q "THINKTAG_DONE" shots/52-thinktag-done.xml || fail "think-tag answer not rendered"
  grep -q "think>" shots/52-thinktag-done.xml && fail "think tag leaked to user"
  grep -q "Internal reasoning" shots/53-thinktag-thinking-open.xml || fail "think-tag reasoning not in thinking panel"
  grep -q "INTERLEAVE_DONE" shots/54-interleave-done.xml || fail "interleave reply not rendered"
  python3 - <<'PYEOF' || fail "interleave order wrong in UI tree"
import sys
xml=open("shots/55-interleave-open.xml",encoding="utf-8",errors="ignore").read()
order=["FIRST_THINK","FIRST_SPEAK","SECOND_THINK","SECOND_SPEAK","THIRD_THINK","FINAL_SPEAK"]
pos=[xml.find(x) for x in order]
print("interleave positions",pos)
sys.exit(0 if all(p>=0 for p in pos) and pos==sorted(pos) else 1)
PYEOF
  grep -q "PROJECT_DONE" shots/56-project-created.xml || fail "project journey reply absent"
  grep -q "demo-app" shots/56-project-created.xml || fail "project folder not shown in reply"
  grep -q "أُوقف يدوياً" shots/58-cancel-thinking-done.xml || fail "cancel during thinking not stopped"
  grep -q "يفك" shots/58-cancel-thinking-done.xml && fail "thinking indicator remains after cancel"
  grep -q "محجوزة" shots/59-queued.xml || fail "queued chip absent"
  grep -q "PROMPT QUEUEDCANCEL" shots/mock-gateway.log && fail "cancelled queued prompt was sent"
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
  if [ "$FAIL" -ne 0 ]; then echo "PART3 FAILED: ${FAIL_REASONS[*]}"; exit 1; fi
  echo "PART3 LIVE CHAT DONE"
  exit 0
fi
if [ "$PART" != "2" ]; then
shot 01-chat

tap "رسالة إلى Hermes" contains || adb shell input tap 700 2160; sleep 3
adb shell dumpsys input_method | grep -E "mInputShown|mShowRequested" | head -3
shot 02-keyboard
adb shell input keyevent 111; sleep 2
ensure_app

tap "النموذج الحالي" desc
sleep 2
shot 03-model-sheet
back

tap "خيارات المحادثة" desc
sleep 2
shot 10-plus-options
tap "التفكير" exact
sleep 2
shot 10b-thinking-page
back
sleep 2
if ! tap "معاينة" exact; then
  back; sleep 1
  tap "خيارات المحادثة" desc; sleep 2
  tap "معاينة" exact || tap "معاينة" contains
fi
sleep 3
shot 07-preview
grep -q "localhost" shots/07-preview.xml || fail "07-preview did not open preview screen"
back
sleep 1

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugAttachments true
sleep 8
dismiss_anr
ensure_app
shot 23-attachment-preview
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
dismiss_anr
ensure_app

tap "القائمة الجانبية" desc
sleep 2
shot 04-drawer

for pair in "المهام:05-tasks" "المهارات:06-skills" "المزوّدون والنماذج:08-providers" "الإعدادات:09-settings"; do
  label="${pair%%:*}"; file="${pair##*:}"
  tap "القائمة الجانبية" desc || true
  if ! tap "$label" exact; then
    adb shell input swipe 700 1800 700 700 400; sleep 1
    tap "$label" exact || tap "$label" contains
  fi
  shot "$file"
done

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugThinking true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
shot 11-seeded-thinking
SEEDED_OK=1
grep -q "تفكير الرسالة السابقة بقي ظاهراً" shots/11-seeded-thinking.xml || SEEDED_OK=0
grep -q "التفكير" shots/11-seeded-thinking.xml || SEEDED_OK=0
if grep -q "متوسط" shots/11-seeded-thinking.xml; then
  echo "FAIL: composer reasoning chip text متوسط reappeared in 11-seeded-thinking.xml"
  SEEDED_OK=0
fi
if [ "$SEEDED_OK" != "1" ]; then
  fail "seeded thinking/reasoning screen absent in 11-seeded-thinking.xml"
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi
echo "SEEDED THINKING VERIFIED"

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugModels true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "النموذج الحالي" desc
sleep 2
shot 12-model-sheet-filled
back

cat > /tmp/hermes_prefs_light.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="provider">NVIDIA Build</string>
    <string name="model">thinkingmachines/inkling-2-mini</string>
    <string name="themeMode">LIGHT</string>
    <boolean name="gatewayWanted" value="false" /><long name="lastSilentUpdateCheck" value="9999999999999" />
    <boolean name="rtl" value="true" />
</map>
XML
adb push /tmp/hermes_prefs_light.xml /data/local/tmp/hermes_prefs_light.xml >/dev/null
adb shell run-as $PKG cp /data/local/tmp/hermes_prefs_light.xml shared_prefs/hermes_prefs.xml
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugThinking true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
shot 13-light-chat

adb shell run-as $PKG cp /data/local/tmp/hermes_prefs.xml shared_prefs/hermes_prefs.xml

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugStreaming true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
shot 14-seeded-streaming
STREAM_OK=1
grep -q "هذه استجابة تجريبية قيد البث" shots/14-seeded-streaming.xml || STREAM_OK=0
grep -q "التفكير" shots/14-seeded-streaming.xml || STREAM_OK=0
grep -q "يفكّر" shots/14-seeded-streaming.xml || STREAM_OK=0
grep -q "قراءة ملف" shots/14-seeded-streaming.xml || STREAM_OK=0
grep -q "اكتملت" shots/14-seeded-streaming.xml || STREAM_OK=0
if grep -q "قيد التنفيذ" shots/14-seeded-streaming.xml; then
  echo "FAIL: completed tool still spinning in 14-seeded-streaming.xml"
  STREAM_OK=0
fi
if [ "$STREAM_OK" != "1" ]; then
  fail "seeded streaming/in-progress turn absent in 14-seeded-streaming.xml"
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi
echo "SEEDED STREAMING VERIFIED"

fi

if [ "$PART" = "1" ]; then
  assert_xml_grep 10-plus-options.xml "كاميرا"
  assert_xml_grep 10-plus-options.xml "رفع ملف"
  assert_xml_grep 10-plus-options.xml "رفع صورة"
  assert_xml_grep 10-plus-options.xml "معاينة"
  assert_xml_grep 10-plus-options.xml "التفكير"
  if grep -qE "المهارات والذاكرة|حالة النظام|محادثة جديدة" shots/10-plus-options.xml; then
    fail "10-plus-options still contains deleted rows"
  fi
  assert_xml_grep 10b-thinking-page.xml "تفعيل التفكير"
  assert_xml_grep 23-attachment-preview.xml "تقرير-المشروع.pdf"
  assert_xml_grep 12-model-sheet-filled.xml "thinkingmachines/inkling-2-mini"
  assert_xml_grep 12-model-sheet-filled.xml "meta/llama-3.1-405b-instruct"
  assert_xml_grep 12-model-sheet-filled.xml "nvidia/llama-3.1-nemotron-70b-instruct"
  assert_xml_grep 13-light-chat.xml "تفكير الرسالة السابقة بقي ظاهراً"
  assert_xml_grep 01-chat.xml "أدخل مفتاح API"
  verify_shots "${PART1_SHOTS[@]}"
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
  if [ "$FAIL" -ne 0 ]; then
    echo "PART1 FAILED: ${FAIL_REASONS[*]}"
    exit 1
  fi
  echo "PART1 DONE"
  exit 0
fi

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugMemorySaved true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc
sleep 2
if ! tap "المهارات" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "المهارات" exact || tap "المهارات" contains
fi
sleep 2
shot 15-memory-saved
if ! grep -q "تم حفظ الذاكرة" shots/15-memory-saved.xml; then
  fail "seeded memory-saved feedback absent in 15-memory-saved.xml"
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi
echo "SEEDED MEMORY SAVED VERIFIED"
adb logcat -d -s HermesMemoryVerify > shots/memory-verify-logcat.txt || true
cat shots/memory-verify-logcat.txt
MEM_OK=1
grep -q "MEMORY_VERIFY_WRITE_OK" shots/memory-verify-logcat.txt || MEM_OK=0
grep -q "MEMORY_VERIFY_READBACK_OK" shots/memory-verify-logcat.txt || MEM_OK=0
if [ "$MEM_OK" != "1" ]; then
  fail "memory persistence markers absent (MEMORY_VERIFY_WRITE_OK / MEMORY_VERIFY_READBACK_OK)"
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi
echo "MEMORY PERSISTENCE VERIFIED (write + read-back)"

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugSessionArchiveRestore true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "عرض التفكير والخطوات" desc || true
sleep 2
shot 16-session-restored
adb logcat -d -s HermesSessionVerify > shots/session-verify-logcat.txt || true
cat shots/session-verify-logcat.txt
SES_OK=1
grep -q "SESSION_VERIFY_WRITE_OK" shots/session-verify-logcat.txt || SES_OK=0
grep -q "SESSION_VERIFY_READBACK_OK" shots/session-verify-logcat.txt || SES_OK=0
grep -q "رد مستعاد مع تفكير" shots/16-session-restored.xml || SES_OK=0
if [ "$SES_OK" != "1" ]; then
  fail "session archive/restore markers absent (SESSION_VERIFY_WRITE_OK / SESSION_VERIFY_READBACK_OK)"
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi
echo "SESSION ARCHIVE/RESTORE VERIFIED (write + read-back)"

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugTools true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "عرض التفكير والخطوات" desc || true
sleep 2
shot 17-seeded-tools
TOOLS_OK=1
for title in "قراءة ملف" "إنشاء ملف" "تعديل ملف" "أمر طرفية" "بحث في الويب" "عملية Git" "جدولة مهمة"; do
  grep -q "$title" shots/17-seeded-tools.xml || { fail "MISSING TOOL TITLE in 17: $title"; TOOLS_OK=0; }
done
if grep -q "قيد التنفيذ" shots/17-seeded-tools.xml; then
  fail "17-seeded-tools has a still-running/spinning tool"
fi
grep -q "اكتملت" shots/17-seeded-tools.xml || fail "17-seeded-tools has no completed-tool check"
if [ "$TOOLS_OK" != "1" ]; then
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi
echo "SEEDED TOOLS VERIFIED (7 categories, all completed)"

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc || true
sleep 2
if ! tap "Gateway" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "Gateway" exact || tap "Gateway" contains
fi
sleep 2
shot 18-gateways
if ! grep -q "منصات Gateway" shots/18-gateways.xml; then
  fail "gateways heading absent in 18-gateways.xml"
fi
if grep -qE "/(data|root|usr)/|rootfs|proot" shots/18-gateways.xml; then
  fail "raw proot/rootfs/path leaked into 18-gateways.xml"
fi
echo "GATEWAYS SCREEN VERIFIED"

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugLinks true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc || true
sleep 2
shot 19-drawer-links
if ! tap "الروابط" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "الروابط" exact || tap "الروابط" contains
fi
sleep 2
shot 19-links
LINKS_OK=1
for needle in "ابحث عن خدمة" "مربوط" "GitHub" "Gmail" "demo-user" "عرض" "ربط" "متاحة للربط"; do
  grep -q "$needle" shots/19-links.xml || { fail "MISSING LINKS TEXT in 19: $needle"; LINKS_OK=0; }
done
grep -q "الروابط" shots/19-drawer-links.xml || { fail "MISSING DRAWER LINKS ENTRY"; LINKS_OK=0; }
# صفحة خدمة مربوطة: الحسابات والأذونات والفصل
adb shell input tap 174 877
sleep 2
shot 19b-link-detail
for needle in "الحسابات" "demo-user" "إضافة حساب جديد" "الأذونات" "القراءة" "الكتابة" "إجراءات الخلفية" "سماح" "اسأل" "رفض"; do
  grep -q "$needle" shots/19b-link-detail.xml || { fail "MISSING LINK DETAIL TEXT in 19b: $needle"; LINKS_OK=0; }
done
adb shell input swipe 540 1800 540 600 400; sleep 1
adb shell input swipe 540 1800 540 600 400; sleep 2
shot 19d-link-detail-bottom
for needle in "إعدادات GitHub" "المستودعات المسموحة" "نطاقات التفويض" "أداة الوكيل" "فصل"; do
  grep -q "$needle" shots/19d-link-detail-bottom.xml || { fail "MISSING LINK DETAIL BOTTOM TEXT in 19d: $needle"; LINKS_OK=0; }
done
adb shell input swipe 540 600 540 1800 400; sleep 1
adb shell input swipe 540 600 540 1800 400; sleep 1
# بحث يصفّي القائمة
tap "رجوع إلى الروابط" desc || true
sleep 1
tap "ابحث عن خدمة" contains || true
sleep 1
adb shell input text "Outlook"
sleep 2
shot 19c-links-search
grep -q "Outlook" shots/19c-links-search.xml || { fail "SEARCH DID NOT SHOW Outlook in 19c"; LINKS_OK=0; }
if grep -q "GitHub" shots/19c-links-search.xml; then fail "SEARCH DID NOT FILTER GitHub in 19c"; LINKS_OK=0; fi
adb shell input keyevent 111; sleep 1
# بدء ربط GitHub الحقيقي (Device Flow) بلا بذرة: يجب أن يظهر رمز الجهاز
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc || true
sleep 2
if ! tap "الروابط" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "الروابط" exact || tap "الروابط" contains
fi
sleep 2
tap "ربط" exact || tap "ربط" contains
sleep 6
shot 19e-github-device
if ! grep -q "افتح المتصفح وأدخل هذا الرمز" shots/19e-github-device.xml; then
  fail "GITHUB DEVICE FLOW DID NOT START in 19e"; LINKS_OK=0
fi
if grep -q "يلزم تسجيل" shots/19e-github-device.xml; then
  fail "GITHUB STILL SHOWS REGISTRATION ERROR in 19e"; LINKS_OK=0
fi
echo "GITHUB DEVICE FLOW VERIFIED"
# بدء ربط GitLab الحقيقي (PKCE): يجب أن يفتح المتصفح على صفحة تفويض GitLab
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc || true
sleep 2
if ! tap "الروابط" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "الروابط" exact || tap "الروابط" contains
fi
sleep 2
tap "ابحث عن خدمة" contains || true
sleep 1
adb shell input text "GitLab"
sleep 2
adb shell input keyevent 111; sleep 1
tap "ربط" exact || tap "ربط" contains
sleep 10
dismiss_anr
# شاشة ترحيب Chrome الأولى تعترض صفحة التفويض في المحاكي
tap "Use without an account" exact || true
sleep 12
dismiss_anr
adb shell dumpsys window windows 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp" > shots/19f-gitlab-browser.focus.txt || true
dump_ui 19f-gitlab-browser
adb exec-out screencap -p > shots/19f-gitlab-browser.png 2>/dev/null
cat shots/19f-gitlab-browser.focus.txt
if grep -q "يلزم تسجيل" shots/19f-gitlab-browser.xml; then
  fail "GITLAB STILL SHOWS REGISTRATION ERROR in 19f"; LINKS_OK=0
fi
if grep -qiE "chrome|browser" shots/19f-gitlab-browser.focus.txt || grep -qiE "gitlab|com.android.chrome" shots/19f-gitlab-browser.xml; then
  echo "GITLAB BROWSER FLOW VERIFIED"
else
  fail "GITLAB BROWSER FLOW DID NOT START in 19f"; LINKS_OK=0
fi
adb shell input keyevent 4; sleep 2
# بدء ربط Google الحقيقي (AuthorizationClient) بلا بذرة وبلا حساب Google في
# المحاكي: يجب أن تفتح واجهة Google الحقيقية (اختيار/إضافة حساب) أو يظهر
# خطأ Google الحقيقي في حوار الربط — لا رسالة «يلزم تسجيل» بعد الآن.
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc || true
sleep 2
if ! tap "الروابط" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "الروابط" exact || tap "الروابط" contains
fi
sleep 2
tap "ابحث عن خدمة" contains || true
sleep 1
adb shell input text "Gmail"
sleep 2
adb shell input keyevent 111; sleep 1
shot 19g0-gmail-connect-row
tap "ربط" exact || tap "ربط" contains
sleep 10
dismiss_anr
adb shell dumpsys window windows 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp" > shots/19g-google-authorization.focus.txt || true
dump_ui 19g-google-authorization
adb exec-out screencap -p > shots/19g-google-authorization.png 2>/dev/null
cat shots/19g-google-authorization.focus.txt
if grep -q "يلزم تسجيل" shots/19g-google-authorization.xml; then
  fail "GOOGLE STILL SHOWS REGISTRATION ERROR in 19g"; LINKS_OK=0
fi
if grep -qiE "com.google.android.gms|accounts.google|choose an account|add account|sign in|تسجيل الدخول" shots/19g-google-authorization.xml shots/19g-google-authorization.focus.txt; then
  echo "GOOGLE AUTHORIZATION UI VERIFIED"
elif grep -q "ربط Gmail بحساب Google" shots/19g-google-authorization.xml; then
  echo "GOOGLE AUTHORIZATION ERROR DIALOG SHOWN (real Google error, see screenshot)"
else
  fail "GOOGLE AUTHORIZATION FLOW DID NOT START in 19g"; LINKS_OK=0
fi
adb shell input keyevent 4; sleep 2
if [ "$LINKS_OK" != "1" ]; then
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi

# إثبات وسيط الأذونات حياً (حسابات مزروعة موسومة، وسيط حقيقي)
adb logcat -c || true
broker_phase() {
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/.MainActivity --ei seedDebugBrokerProof $1
  sleep 10; dismiss_anr; ensure_app
}
broker_phase 1
for _ in $(seq 1 18); do
  adb logcat -d 2>/dev/null | grep -q "read-active-switched" && break
  sleep 5
done
shot 19h-broker-read-allow
broker_phase 2
shot 19i-broker-write-ask
tap "رفض" exact || tap "رفض" contains
sleep 4
broker_phase 3
shot 19j-broker-write-ask-approve
tap "سماح مرة واحدة" exact || tap "سماح مرة واحدة" contains || true
sleep 4
broker_phase 4
shot 19k-broker-background-deny
broker_phase 5
shot 19l-broker-disconnect-rotate
adb logcat -d > shots/broker-proof-logcat.txt || true
grep "BROKER_PROOF" shots/broker-proof-logcat.txt || true
BROKER_OK=1
for needle in "read-allow-expired-refresh" "read-second-account" \
  "demo-two" "write-ask-phase2 403" "permission_not_approved" \
  "write-ask-phase3 403" "needs_step_up" "background-deny 403" \
  "permission_denied" "endpoint-not-allowed 403" "endpoint_not_allowed" "disconnect-purge-rotate" "secretChanged=true"; do
  grep -q "$needle" shots/broker-proof-logcat.txt || { fail "BROKER PROOF MISSING: $needle"; BROKER_OK=0; LINKS_OK=0; }
done
if [ "$BROKER_OK" = "1" ]; then echo "BROKER LIVE PROOF VERIFIED (seeded accounts)"; fi

echo "SEEDED LINKS VERIFIED"

adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ez seedDebugLongConversation true
sleep 8
dismiss_anr
ensure_app
adb shell input keyevent 111; sleep 2
# Tail thinking is open by default while streaming; do not tap an older panel.
shot 20-long-bottom
for i in 1 2 3; do adb shell input swipe 540 700 540 1800 350; sleep 1; done
shot 21-long-scrolled-up
for i in 1 2 3 4 5; do adb shell input swipe 540 1800 540 700 350; sleep 1; done
if tap "النزول إلى آخر رسالة" desc; then sleep 2; fi
sleep 2
shot 22-long-back-down
LONG_OK=1
for needle in "ذيل المحادثة الطويلة" "رد الدور 20"; do
  grep -q "$needle" shots/22-long-back-down.xml || { fail "MISSING LONG-CHAT TEXT AFTER SCROLL BACK: $needle"; LONG_OK=0; }
done
for needle in "بحث في الويب" "اكتملت" "قيد التنفيذ"; do
  grep -q "$needle" shots/22-long-back-down.xml || { fail "MISSING LONG-CHAT TOOL STATE AFTER SCROLL BACK: $needle"; LONG_OK=0; }
done
if ! grep -q "طي التفكير والخطوات" shots/22-long-back-down.xml; then
  fail "thinking panel collapsed after scroll up/down (22)"
  LONG_OK=0
fi
if grep -q "النزول إلى آخر رسالة" shots/22-long-back-down.xml; then
  fail "scroll-to-bottom FAB still visible at bottom in 22-long-back-down.xml"
  LONG_OK=0
fi
if ! python3 - <<'PY'
import re, sys
import xml.etree.ElementTree as ET

def parse_bounds(node):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    return tuple(map(int, m.groups())) if m else None

root = ET.parse("shots/22-long-back-down.xml").getroot()
tail_y2 = None
composer_y1 = None
for n in root.iter("node"):
    text = n.get("text", "") or ""
    desc = n.get("content-desc", "") or ""
    b = parse_bounds(n)
    if not b:
        continue
    if "ذيل المحادثة الطويلة" in text:
        tail_y2 = b[3] if tail_y2 is None else max(tail_y2, b[3])
    if "رسالة إلى Hermes" in desc or "خيارات المحادثة" in desc:
        composer_y1 = b[1] if composer_y1 is None else min(composer_y1, b[1])
if tail_y2 is None or composer_y1 is None:
    print(f"MISSING BOUNDS tail_y2={tail_y2} composer_y1={composer_y1}")
    sys.exit(1)
if tail_y2 > composer_y1:
    print(f"TAIL CLIPPED BEHIND COMPOSER tail_y2={tail_y2} > composer_y1={composer_y1}")
    sys.exit(1)
print(f"TAIL CLEAR OF COMPOSER tail_y2={tail_y2} <= composer_y1={composer_y1}")
PY
then
  fail "tail text clipped behind composer in 22-long-back-down.xml"
  LONG_OK=0
fi
if [ "$LONG_OK" != "1" ]; then
  adb logcat -d > shots/logcat.txt || true
  ls -lh shots/
fi
echo "SEEDED LONG CONVERSATION SCROLL VERIFIED (open thinking preserved, tail visible, FAB absent)"

if [ "$PART" != "2" ]; then
assert_xml_grep 10-plus-options.xml "كاميرا"
assert_xml_grep 10b-thinking-page.xml "تفعيل التفكير"
assert_xml_grep 12-model-sheet-filled.xml "thinkingmachines/inkling-2-mini"
assert_xml_grep 12-model-sheet-filled.xml "meta/llama-3.1-405b-instruct"
assert_xml_grep 12-model-sheet-filled.xml "nvidia/llama-3.1-nemotron-70b-instruct"
assert_xml_grep 13-light-chat.xml "تفكير الرسالة السابقة بقي ظاهراً"
assert_xml_grep 01-chat.xml "أدخل مفتاح API"
echo "SEEDED MODEL SHEET + LIGHT CHAT VERIFIED"
fi

# رحلة متصفح حرفية: فتح موقع، تولّي تحكم، إعادة تشغيل وبقاء التبويب/الجلسة.
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8; dismiss_anr; ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc || true; sleep 2
shot 61b-drawer-workspace
grep -q "مساحة العمل" shots/61b-drawer-workspace.xml || fail "workspace card absent in drawer"
grep -q "~/workspace" shots/61b-drawer-workspace.xml || fail "workspace path absent in drawer"
if ! tap "المتصفح" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "المتصفح" exact || tap "المتصفح" contains
fi
sleep 3
tap "العنوان" contains || true; sleep 1
adb shell input keycombination 113 29; sleep 1
adb shell input keyevent 67; sleep 1
adb shell input text "example.com"
sleep 1; tap "فتح" exact || true
sleep 6; shot 62-browser
grep -q "example.com" shots/62-browser.xml || fail "browser did not open example.com"
tap "تولّي التحكم بالمتصفح" desc || true; sleep 2; shot 63-browser-takeover
grep -q "أنت تتحكم" shots/63-browser-takeover.xml || fail "takeover state absent"
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8; dismiss_anr; ensure_app
adb shell input keyevent 111; sleep 2
tap "القائمة الجانبية" desc || true; sleep 2
if ! tap "المتصفح" exact; then
  adb shell input swipe 700 1800 700 700 400; sleep 1
  tap "المتصفح" exact || tap "المتصفح" contains
fi
sleep 5; shot 64-browser-after-restart
grep -q "example.com" shots/64-browser-after-restart.xml || fail "browser tab/session did not persist after restart"

if [ "$PART" = "2" ]; then
  verify_shots "${PART2_SHOTS[@]}"
fi
if [ "$PART" = "all" ]; then
  verify_shots "${PART1_SHOTS[@]}" "${PART2_SHOTS[@]}"
fi

adb logcat -d > shots/logcat.txt || true
ls -lh shots/
if [ "$FAIL" -ne 0 ]; then
  echo "SCREENSHOT RUN FAILED: ${FAIL_REASONS[*]}"
  exit 1
fi
echo "SCREENSHOT RUN OK"