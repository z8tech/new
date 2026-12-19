set -x
O=/tmp/shots; mkdir -p $O
adb install -r app/build/outputs/apk/debug/app-debug.apk
for i in $(seq 1 30); do adb shell ping -c1 -W2 8.8.8.8 >/dev/null 2>&1 && break; sleep 2; done
adb shell settings put global hide_error_dialogs 1
sleep 20
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null
adb logcat -c
adb shell am start -n com.mothersbdsoft.app/.MainActivity
for t in 02 04 06 08 10 12 14; do adb exec-out screencap -p > $O/t_$t.png; sleep 0.6; done
sleep 3; adb exec-out screencap -p > $O/t_30.png
for i in 1 2 3 4 5; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null
  B=$(grep -oE 'text="(Allow|While using the app)"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' /tmp/ui.xml | head -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]')
  [ -z "$B" ] && break
  adb exec-out screencap -p > $O/perm_$i.png
  read x1 y1 x2 y2 <<< $(echo $B | tr '[],' '   ')
  adb shell input tap $(( (x1+x2)/2 )) $(( (y1+y2)/2 )); sleep 1.5
done
sleep 2; adb shell input keyevent 111; sleep 1; adb exec-out screencap -p > $O/login.png
adb shell input swipe 540 700 540 1700 900 & sleep 0.8; adb exec-out screencap -p > $O/pull_mid.png; wait; sleep 0.3; adb exec-out screencap -p > $O/pull_after.png
sleep 5; adb exec-out screencap -p > $O/pull_done.png
for p in add-agent-from-login support-chat; do
  adb shell am start -a android.intent.action.VIEW -d "https://mothersbdsoft.com/$p" -n com.mothersbdsoft.app/.MainActivity
  sleep 6; adb shell input keyevent 111; sleep 1; adb exec-out screencap -p > $O/page_$p.png
done
adb shell input keyevent 4; sleep 2; adb exec-out screencap -p > $O/back1.png
adb logcat -d > $O/logcat_full.txt
grep -iE "FATAL|destroy\(\) called|CONSOLE" $O/logcat_full.txt | tail -100 > $O/logcat.txt
