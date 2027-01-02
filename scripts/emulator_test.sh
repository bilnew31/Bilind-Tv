#!/bin/bash
O=reports/emu; rm -rf $O; mkdir -p $O
A=com.bilind.tv
shot(){ adb exec-out screencap -p > /tmp/s.png; python3 - "$O/$1.jpg" <<'P'
import sys,subprocess
subprocess.run(["ffmpeg","-loglevel","error","-y","-i","/tmp/s.png","-vf","scale=1280:-1","-q:v","4",sys.argv[1]])
P
}
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.7; done; }
which ffmpeg >/dev/null || sudo apt-get install -y -qq ffmpeg >/dev/null
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n $A/.MainActivity; sleep 14; shot 01_home
if [ "$2" = cfg ]; then
  # ڕێکخستنێن Bilind Admin: پۆل، ڕەنگ، پەیام، پێشی، لۆگۆ … جارا دووێ ڕەنگ دهێتە دیتن
  adb shell am force-stop $A; sleep 1; adb shell am start -n $A/.MainActivity; sleep 1; shot 20_splash; sleep 13; shot 21_home
  if [ "$1" = phone ]; then
    python3 scripts/tap_text.py "GROUPS" >> $O/taps.txt; sleep 3; shot 22_groups
    python3 scripts/tap_text.py "تاقیکرنا پۆلێ" >> $O/taps.txt; sleep 3; shot 23_custom
  else
    k BACK; sleep 1; k DPAD_LEFT; k DPAD_CENTER; sleep 3; shot 22_groups; k DPAD_CENTER; sleep 3; shot 23_first_group; k BACK; sleep 1; k BACK; sleep 2
    k DPAD_DOWN DPAD_DOWN; sleep 2; shot 24_rows; k DPAD_CENTER; sleep 14; shot 25_player
  fi
  adb logcat -d | grep -E "FATAL|E AndroidRuntime" | tail -40 > $O/log.txt; echo "pid $(adb shell pidof $A)" >> $O/log.txt
  exit 0
fi
if [ "$1" = phone ]; then
  # موبایل: دوگمەیا «فیلم» د شریتێ خوارێ دا (سێیەم ژ لایێ ڕاستێ)
  W=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); X=${W%x*}; Y=${W#*x}
  t(){ python3 scripts/tap_text.py "$1" >> $O/taps.txt; }
  adb shell input swipe $((X/2)) $((Y*7/10)) $((X/2)) $((Y*3/10)) 400; sleep 2; shot 01b_down
  adb shell input swipe $((X/2)) $((Y*7/10)) $((X/2)) $((Y*2/10)) 400; sleep 2; shot 01c_down
  t "پۆلێن"; sleep 2; t "سەرەکی"; sleep 5; shot 01d_home_again
  t "فیلم"; sleep 4; shot 02_films
  t "کەرگویشکێ مەزن"; sleep 25; shot 04_play
  adb shell input tap $((Y/2)) $((X/2)); sleep 1; shot 05_controls
  k BACK; sleep 3; shot 06_back
  adb logcat -d | grep -E "FATAL|E AndroidRuntime" | tail -40 > $O/log.txt
  exit 0
fi
# مێنیو: Back مێنیوێ ڤەدکەت، پاشی بۆ فیلمان
k BACK; sleep 1; shot 02_menu
k DPAD_LEFT DPAD_LEFT; shot 03_menu_films
k DPAD_CENTER; sleep 5; shot 04_films
k DPAD_LEFT; shot 05_films_second
k DPAD_DOWN DPAD_DOWN; sleep 1; shot 06_films_down
k DPAD_UP DPAD_UP DPAD_UP; sleep 1; shot 07_chips
k DPAD_LEFT DPAD_LEFT DPAD_CENTER; sleep 3; shot 08_chip_picked
k DPAD_DOWN DPAD_CENTER; sleep 25; shot 09_play
k DPAD_CENTER; sleep 1; shot 10_pause
k DPAD_CENTER DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT; sleep 12; shot 11_seek
sleep 3; k BACK; sleep 2; shot 12_back
k DPAD_CENTER; sleep 15; shot 13_resume
k BACK; sleep 1; k BACK; sleep 3; shot 14_home_again
k $(for i in 1 2 3 4 5 6 7 8; do echo DPAD_DOWN; done); sleep 2; shot 15_home_rows
adb logcat -d | grep -E "E AndroidRuntime|FATAL|ExoPlayerImplInternal" | tail -60 > $O/log.txt
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumed" >> $O/log.txt
true
