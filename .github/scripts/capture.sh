set -x
O=/tmp/shots; mkdir -p $O
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n com.mothersbdsoft.app/.MainActivity
for t in 01 02 03 04 05 06 07 08 09 10 11 12 13 14 15 16 17 18 19 20; do
  adb exec-out screencap -p > $O/t_$t.png; sleep 0.4
done
sleep 3; adb exec-out screencap -p > $O/t_30.png
for i in 1 2 3 4 5; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null
  B=$(grep -oE 'text="(Allow|While using the app|Only this time)"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' /tmp/ui.xml | head -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]')
  [ -z "$B" ] && break
  adb exec-out screencap -p > $O/perm_$i.png
  read x1 y1 x2 y2 <<< $(echo $B | tr '[],' '   ')
  adb shell input tap $(( (x1+x2)/2 )) $(( (y1+y2)/2 )); sleep 1.5
done
sleep 2; adb exec-out screencap -p > $O/after_perms.png
adb shell input swipe 540 900 540 1900 300; sleep 1.5; adb exec-out screencap -p > $O/after_swipe_down.png
adb shell input swipe 540 1900 540 700 300; sleep 1; adb exec-out screencap -p > $O/after_swipe_up.png
adb shell input keyevent 4; sleep 1; adb exec-out screencap -p > $O/back.png
adb logcat -d > $O/logcat_full.txt
grep -iE "FATAL|AndroidRuntime: (FATAL|java)|destroy\(\) called|Console" $O/logcat_full.txt | tail -100 > $O/logcat.txt
