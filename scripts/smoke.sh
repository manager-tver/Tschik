#!/usr/bin/env bash
# Проверка: APK ставится, приложение открывается на главном экране и не падает.
set -euo pipefail

PKG=com.tohavpn.tschetnik
ACT=$PKG/.MainActivity
OUT=smoke-output
mkdir -p "$OUT"

echo "== Установка APK =="
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Разрешаем уведомления заранее, чтобы при первом запуске не было диалога.
# На Android 7 этой команды нет — просто игнорируем ошибку.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null || true

check_not_crashed() {
  local out
  out=$(adb logcat -d -b crash 2>/dev/null || true)
  if [ -z "$out" ]; then
    out=$(adb logcat -d 2>/dev/null | grep -A 30 "FATAL EXCEPTION" || true)
  fi
  if echo "$out" | grep -q "$PKG"; then
    echo "FAIL: обнаружен краш приложения"
    echo "$out" | tail -60
    return 1
  fi
}

echo "== Первый запуск =="
START_OUT=$(adb shell am start -W -n "$ACT")
echo "$START_OUT"
if ! echo "$START_OUT" | grep -q "Status: ok"; then
  echo "FAIL: Activity не запустилась"
  adb logcat -d | tail -80
  exit 1
fi
sleep 12

PID=$(adb shell pidof "$PKG" | tr -d '\r' || true)
echo "pid: $PID"
if [ -z "$PID" ]; then
  echo "FAIL: процесс приложения не работает"
  adb logcat -d | tail -80
  exit 1
fi

check_not_crashed

FOCUS=$(adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp" || true)
echo "focus: $FOCUS"
if ! echo "$FOCUS" | grep -q "$PKG"; then
  echo "FAIL: главный экран не в фокусе"
  adb exec-out screencap -p > "$OUT/fail-focus.png" || true
  exit 1
fi

# Дерево доступности: на главном экране должно быть название приложения.
UI_OK=0
for attempt in 1 2 3; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > "$OUT/ui.xml" 2>/dev/null || true
  if [ -s "$OUT/ui.xml" ] && grep -q "TСчетчик" "$OUT/ui.xml"; then
    UI_OK=1
    break
  fi
  sleep 3
done
if [ "$UI_OK" != "1" ]; then
  echo "FAIL: не найден главный экран (TСчетчик) в дереве доступности"
  adb exec-out screencap -p > "$OUT/fail-ui.png" || true
  exit 1
fi

adb exec-out screencap -p > "$OUT/first-launch.png"
echo "OK: приложение открылось на главном экране и не упало"

# Сценарий «разрешение на уведомления не дали» (актуально для Android 13+;
# на старых версиях команды просто не выполняются).
echo "== Повторный запуск без разрешения на уведомления =="
adb shell pm revoke "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell pm set-permission-flags "$PKG" android.permission.POST_NOTIFICATIONS user-fixed 2>/dev/null || true
adb shell am force-stop "$PKG"
sleep 1

RESTART_OUT=$(adb shell am start -W -n "$ACT")
echo "$RESTART_OUT"
if ! echo "$RESTART_OUT" | grep -q "Status: ok"; then
  echo "FAIL: повторный запуск не удался"
  exit 1
fi
sleep 8

PID2=$(adb shell pidof "$PKG" | tr -d '\r' || true)
echo "pid after deny: $PID2"
if [ -z "$PID2" ]; then
  echo "FAIL: приложение упало после отказа в уведомлениях"
  adb logcat -d | tail -80
  exit 1
fi
check_not_crashed

adb exec-out screencap -p > "$OUT/after-deny.png"
echo "OK: без разрешения на уведомления приложение тоже открывается"
