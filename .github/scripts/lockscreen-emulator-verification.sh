#!/usr/bin/env bash
set -euo pipefail
adb shell input keyevent 224
adb shell wm dismiss-keyguard
adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
if [[ "$1" == "thirty-minute" ]]; then
  adb shell dumpsys battery unplug
  # Stock Android may keep the device out of deep idle when it sees an alarm within 30 min.
  # Change only this admission threshold on the disposable emulator, not the alarm deadline.
  adb shell settings put global device_idle_constants min_time_to_alarm=60000
  sleep 2
  adb shell dumpsys deviceidle | grep -F min_time_to_alarm
  TIMEOUT=1950
  TEST='com.example.LockscreenSitProbe#scheduledEndRingsOnceWhileLockedAfterServiceStops'
  SIT_MINUTES=30
  COUNT=1
else
  TIMEOUT=340
  TEST='com.example.LockscreenSitProbe'
  SIT_MINUTES=1
  COUNT=3
fi
timeout "$TIMEOUT" adb shell am instrument -w -r -e screenoff_target_minutes "$SIT_MINUTES" -e class "$TEST" com.tdwhere.zentimer.test/androidx.test.runner.AndroidJUnitRunner > /tmp/zen-probe.txt
cat /tmp/zen-probe.txt
timeout 10 adb logcat -d -s ZenLockscreenProbe AndroidRuntime > /tmp/zen-device-log.txt || true
cat /tmp/zen-device-log.txt
if [[ "$COUNT" == 1 ]]; then
  grep -Eq '^OK \(1 tests?\)$' /tmp/zen-probe.txt
else
  grep -Fx 'OK (3 tests)' /tmp/zen-probe.txt
fi
grep -F "service stopped, final cue remained and played once" /tmp/zen-device-log.txt
