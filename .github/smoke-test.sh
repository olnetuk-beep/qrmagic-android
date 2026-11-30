# Installs the release build, opens each screen, takes screenshots and fails on any crash.
set -e
P=uk.co.qrmagic.app
mkdir -p shots
adb install test.apk
adb logcat -c
shot() { sleep 4; adb exec-out screencap -p > "shots/$1.png"; }
# Taps the first view whose text matches.
tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  xy=$(adb exec-out cat /sdcard/ui.xml | python3 -c '
import re,sys
for n in re.findall(r"<node [^>]*>", sys.stdin.read()):
    if "text=\"%s\"" % sys.argv[1] in n:
        a,b,c,d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups())
        print((a+c)//2, (b+d)//2); break' "$1")
  [ -n "$xy" ] || { echo "Not found: $1"; return 1; }
  adb shell input tap $xy
}
adb shell am start -W -n $P/.HomeActivity; shot 1-home
adb shell "am start -W -n $P/.CreateActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT qrmagic.co.uk"; shot 2-create
tap "Use as My card"; shot 3-my-card
adb shell input keyevent BACK; adb shell input keyevent BACK
adb shell am start -W -n $P/.HomeActivity
tap "History"; shot 4-history
adb shell input keyevent BACK
sleep 2
adb shell pm grant $P android.permission.CAMERA
tap "Scan a QR code"; shot 5-scanner
adb shell input keyevent BACK; sleep 2
tap "Logo QR codes and dynamic codes"; sleep 8; shot 6-website
adb logcat -d -b crash > shots/crash.txt
if grep -q "$P" shots/crash.txt; then cat shots/crash.txt; exit 1; fi
echo "No crashes"
