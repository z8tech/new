set -x
O=/tmp/shots; mkdir -p $O
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n com.mothersbdsoft.app/.MainActivity
for t in 0.5 1.0 1.5 2.0 2.5 3.0 4.0 6.0 9.0; do
  sleep 0.5; [ "$t" = "4.0" ] && sleep 0.5; [ "$t" = "6.0" ] && sleep 1.5; [ "$t" = "9.0" ] && sleep 2.5
  adb exec-out screencap -p > $O/t_$t.png
done
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml $O/ui_perm.xml
# accept permission dialogs
for i in 1 2 3 4; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null
  B=$(grep -oE 'text="(Allow|While using the app|Only this time)"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' /tmp/ui.xml | head -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]')
  [ -z "$B" ] && break
  read x1 y1 x2 y2 <<< $(echo $B | tr '[],' '   ')
  adb shell input tap $(( (x1+x2)/2 )) $(( (y1+y2)/2 )); sleep 1.5
  adb exec-out screencap -p > $O/perm_$i.png
done
sleep 3; adb exec-out screencap -p > $O/after_perms.png
# swipe down on page (pull-to-refresh should not trigger)
adb shell input swipe 540 800 540 1800 300; sleep 1; adb exec-out screencap -p > $O/after_swipe.png
# scroll up
adb shell input swipe 540 1800 540 600 300; sleep 1; adb exec-out screencap -p > $O/scrolled.png
# back press -> exit dialog
adb shell input keyevent 4; sleep 1; adb exec-out screencap -p > $O/back.png
adb logcat -d > $O/logcat_full.txt
grep -iE "AndroidRuntime|FATAL|chromium|Console|mothersbd" $O/logcat_full.txt | tail -200 > $O/logcat.txt
ls -la $O
