#!/bin/bash
set +e
adb install -r app-scaffold/app/build/outputs/apk/debug/app-debug.apk || exit 1
adb shell am start -n com.hermes.android/.MainActivity
sleep 15
adb shell pidof com.hermes.android || { echo "APP DIED ON STARTUP"; adb logcat -d | tail -200; exit 1; }
INSTALLED=0
for i in $(seq 1 25); do
  echo "=== minute $i / 25 ==="
  adb shell run-as com.hermes.android ls files/ 2>&1 | head -20
  if adb shell run-as com.hermes.android ls files/ubuntu-rootfs/.hermes-installed >/dev/null 2>&1; then
    echo "INSTALL COMPLETE (.hermes-installed found)"
    INSTALLED=1
    break
  fi
  adb shell run-as com.hermes.android du -sh files/ubuntu-rootfs 2>/dev/null || true
  adb logcat -d 2>/dev/null | grep -iE 'hermes|proot|ubuntu|install' | tail -5 || true
  if ! adb shell pidof com.hermes.android >/dev/null 2>&1; then
    echo "APP PROCESS DIED DURING INSTALL"
    adb logcat -d | tail -300
    break
  fi
  sleep 60
done
adb exec-out screencap -p > emulator-screenshot.png || true
adb logcat -d > emulator-logcat.txt || true
if [ "$INSTALLED" != "1" ]; then
  echo "INSTALL DID NOT COMPLETE IN 25 MINUTES"
  tail -300 emulator-logcat.txt
  exit 1
fi
echo "=== verify ~/.hermes ==="
adb shell run-as com.hermes.android ls files/ubuntu-rootfs/root/.hermes || exit 1
echo "=== verify API health on 8642 ==="
adb forward tcp:8642 tcp:8642
OK=0
for i in $(seq 1 12); do
  if curl -sf http://127.0.0.1:8642/health; then echo; OK=1; break; fi
  echo "health not ready yet ($i/12), waiting 10s..."
  sleep 10
done
adb exec-out screencap -p > emulator-screenshot.png || true
adb logcat -d > emulator-logcat.txt || true
if [ "$OK" != "1" ]; then
  echo "HEALTH CHECK FAILED"
  tail -300 emulator-logcat.txt
  exit 1
fi
echo "FULL VERIFICATION PASSED: Ubuntu + Hermes installed, API healthy"
