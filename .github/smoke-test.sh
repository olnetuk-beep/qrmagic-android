# Installs the release build, opens each screen, takes screenshots and fails on any crash.
set -e
P=uk.co.qrmagic.app
mkdir -p shots
adb install test.apk
adb logcat -c
shot() { sleep 4; adb exec-out screencap -p > "shots/$1.png"; }
# Prints small copies of the screenshots into the log.
dump() {
  for f in shots/*.png; do
    convert "$f" -quality 90 shot.jpg && echo "SHOT $(basename "$f" .png) $(base64 -w0 shot.jpg)"
  done
}
trap dump EXIT
# Taps the first view whose text matches, scrolling down to find it.
tap() {
  for try in 1 2 3 4; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null
    xy=$(adb exec-out cat /sdcard/ui.xml | python3 -c '
import re,sys
for n in re.findall(r"<node [^>]*>", sys.stdin.read()):
    if "text=\"%s\"" % sys.argv[1] in n:
        a,b,c,d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups())
        print((a+c)//2, (b+d)//2); break' "$1")
    if [ -n "$xy" ]; then adb shell input tap $xy; return 0; fi
    adb shell input swipe 500 1800 500 700 400; sleep 1
  done
  echo "Not found: $1"; shot "failed"; adb logcat -d -b crash; return 1
}
adb shell am start -W -n $P/.HomeActivity; shot 1-home
adb shell "am start -W -n $P/.CreateActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT qrmagic.co.uk"; shot 2-create
tap "Use as My card"; shot 3-my-card
# Restart on the start screen; timed BACK presses can be dropped on a slow emulator.
home() { adb shell am start -W -S -n $P/.HomeActivity; sleep 3; }
home; tap "History"; shot 4-history
adb shell pm grant $P android.permission.CAMERA
home; tap "Scan a QR code"; shot 5-scanner
home
tap "Logo QR codes and dynamic codes"; sleep 8; shot 6-website
home; tap "ID cards"; sleep 10; shot 7-id-cards
adb shell input swipe 500 1700 500 700 600; shot 8-id-card-sample
adb shell input swipe 500 1700 500 900 600; shot 9-id-card-more
adb logcat -d -b crash > shots/crash.txt
if grep -q "$P" shots/crash.txt; then cat shots/crash.txt; exit 1; fi
echo "No crashes"
