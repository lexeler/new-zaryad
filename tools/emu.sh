#!/usr/bin/env bash
# Хелпер для headless-эмулятора: создать AVD, загрузить, ставить APK, снимать скрины.
set -uo pipefail

export ANDROID_SDK_ROOT=/home/lexeler/transcriber-app/.android-sdk
export ANDROID_AVD_HOME=/home/lexeler/.android/avd
export JAVA_HOME=/home/lexeler/transcriber-app/.jdk/jdk-21.0.11+10
SDK="$ANDROID_SDK_ROOT"
ADB="$SDK/platform-tools/adb"
EMU="$SDK/emulator/emulator"
AVDMGR="$SDK/cmdline-tools/latest/bin/avdmanager"
AVD=zaryad_pixel
IMAGE="system-images;android-35;google_apis;x86_64"
PKG=com.lexeler.zaryad
SHOTDIR=/home/lexeler/new_zaryad/shots
mkdir -p "$SHOTDIR"

case "${1:-}" in
  create)
    echo no | "$AVDMGR" create avd -n "$AVD" -k "$IMAGE" -d pixel_6 --force
    # Телефонный профиль: 1080x2400 @ 420dpi, побольше RAM.
    CFG="$ANDROID_AVD_HOME/$AVD.avd/config.ini"
    {
      echo "hw.lcd.density=420"
      echo "hw.lcd.width=1080"
      echo "hw.lcd.height=2400"
      echo "hw.ramSize=3072"
      echo "vm.heapSize=512"
      echo "hw.keyboard=yes"
    } >> "$CFG"
    echo "AVD создан: $AVD"
    ;;
  boot)
    nohup "$EMU" -avd "$AVD" -no-window -no-audio -no-boot-anim -no-snapshot \
      -gpu swiftshader_indirect -accel on -netdelay none -netspeed full \
      > /tmp/emulator.log 2>&1 &
    echo "Эмулятор стартует, PID=$!"
    ;;
  wait)
    "$ADB" wait-for-device
    echo -n "Жду boot_completed"
    for i in $(seq 1 120); do
      b=$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
      if [ "$b" = "1" ]; then echo " — готово"; break; fi
      echo -n "."; sleep 3
    done
    "$ADB" shell input keyevent 82 >/dev/null 2>&1   # разблокировать
    "$ADB" shell settings put global window_animation_scale 0 >/dev/null 2>&1
    "$ADB" shell settings put global transition_animation_scale 0 >/dev/null 2>&1
    "$ADB" shell settings put global animator_duration_scale 1 >/dev/null 2>&1
    ;;
  install)
    "$ADB" install -r -g "${2:-/home/lexeler/new_zaryad/app/build/outputs/apk/debug/app-debug.apk}"
    ;;
  reinstall)
    "$ADB" uninstall "$PKG" >/dev/null 2>&1
    "$ADB" install -g "${2:-/home/lexeler/new_zaryad/app/build/outputs/apk/debug/app-debug.apk}"
    ;;
  launch)
    "$ADB" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
    ;;
  stop)
    "$ADB" shell am force-stop "$PKG"
    ;;
  shot)
    name="${2:-shot}"
    "$ADB" exec-out screencap -p > "$SHOTDIR/$name.png"
    echo "$SHOTDIR/$name.png"
    ;;
  tap)
    "$ADB" shell input tap "$2" "$3"
    ;;
  swipe)
    "$ADB" shell input swipe "$2" "$3" "$4" "$5" "${6:-300}"
    ;;
  text)
    "$ADB" shell input text "$2"
    ;;
  key)
    "$ADB" shell input keyevent "$2"
    ;;
  logcat)
    "$ADB" logcat -d "${2:-*:E}" | tail -n "${3:-100}"
    ;;
  crash)
    "$ADB" logcat -d -b crash | tail -n "${2:-120}"
    ;;
  kill)
    "$ADB" emu kill 2>/dev/null; pkill -f "emulator -avd $AVD" 2>/dev/null; echo "killed"
    ;;
  *)
    echo "usage: emu.sh {create|boot|wait|install|reinstall|launch|stop|shot <name>|tap x y|swipe x1 y1 x2 y2|text|key|logcat|crash|kill}"
    ;;
esac
