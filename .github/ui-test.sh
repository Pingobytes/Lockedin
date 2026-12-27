#!/usr/bin/env bash
# Runs on the Android emulator in CI (see .github/workflows/build.yml).
# Screenshots onboarding, every main tab, Settings and the mindful gate,
# and saves the app's crash log. Output goes to ./screens.
set -x
OUT=screens
mkdir -p $OUT
PKG=com.lockedin.morning

adb root || true
sleep 3
adb wait-for-device
# The file guard-cost.txt holds the number of an old build: compare the cost of the lock service with it.
if [ -s .github/guard-cost.txt ] && [ "${GITHUB_RUN_ATTEMPT:-1}" = 1 ]; then
  curl -fsSLo old.apk "https://github.com/$GITHUB_REPOSITORY/releases/download/build-$(cat .github/guard-cost.txt)/LockedIn.apk" || exit 1
  # Old, new, new, old: a slow change of the machine does not favour one of them. There is no time left for the other checks.
  for r in old1 new1 new2 old2; do case $r in old*) f=old.apk;; *) f=LockedIn.apk;; esac; bash .github/guard-cost.sh $r $f; done
  exit 0
fi
# With no app, all the pictures below would show an empty home screen: stop here and say so.
if ! adb install -r -g LockedIn.apk 2>&1 | tee install.txt | grep -q "^Success"; then
  echo "::error::The app did not install on the emulator: $(tail -1 install.txt)"; cp install.txt $OUT/videos.txt; exit 1
fi
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c

shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$OUT/$1.png"; }

# Taps the first on-screen element whose text is exactly $1.
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  local b
  b=$(adb shell cat /sdcard/ui.xml | grep -o "text=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 \
      | grep -o 'bounds="[^"]*"' | grep -o '[0-9]\+' | tr '\n' ' ')
  local a=($b)
  if [ -z "${a[0]}" ]; then echo "not found: $1"; return 1; fi
  adb shell input tap $(( (a[0] + a[2]) / 2 )) $(( (a[1] + a[3]) / 2 ))
}

# 1. Onboarding (fresh install).
adb shell am start -n $PKG/.ui.main.MainActivity
shot 01-welcome 6
adb shell am force-stop $PKG

# 2. Skip onboarding: write finished-onboarding settings. The lesson lock is off,
#    so the test never gets stuck behind a lesson.
cat > settings.xml <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarded" value="true" />
    <string name="name">Tester</string>
    <boolean name="lessonLock" value="false" />
    <string name="genres">study,educational,tech</string>
    <string name="gatedApps">com.android.chrome</string>
</map>
EOF
adb push settings.xml /data/local/tmp/settings.xml
APPUID=$(adb shell stat -c %u /data/data/$PKG | tr -d '\r')
adb shell mkdir -p /data/data/$PKG/shared_prefs
adb shell cp /data/local/tmp/settings.xml /data/data/$PKG/shared_prefs/settings.xml
adb shell chown -R "$APPUID:$APPUID" /data/data/$PKG/shared_prefs
adb shell chmod 771 /data/data/$PKG/shared_prefs
adb shell chmod 660 /data/data/$PKG/shared_prefs/settings.xml
adb shell restorecon -R /data/data/$PKG/shared_prefs || true

# 3. Main tabs and Settings.
adb shell am start -n $PKG/.ui.main.MainActivity
shot 02-today 6
adb shell input swipe 540 1700 540 500 400
shot 03-today-scrolled
tap_text Learn;  shot 04-learn
tap_text Review; shot 05-review
tap_text You;    shot 06-you
adb shell input tap 960 220   # gear icon, top right of the You tab
shot 07-settings
adb shell input keyevent BACK
sleep 1
adb shell input swipe 540 1700 540 500 400
shot 08-you-scrolled

# 4. Mindful gate: turn on the guard, then open a gated app.
adb shell settings put secure enabled_accessibility_services $PKG/$PKG.guard.GuardService
adb shell settings put secure accessibility_enabled 1
sleep 3
adb shell input keyevent HOME
adb shell monkey -p com.android.chrome -c android.intent.category.LAUNCHER 1
shot 09-gate-breathing 3
shot 10-gate-choice 12

# 5. The mini videos: the app plays them fast and says which words it did not find. A run has time for one part of the
#    list. "Re-run" of this job (attempt 2, 3, …) takes the next part and starts again after the last one. .github/videos.txt can name the ids to check.
adb shell am force-stop $PKG
adb shell am force-stop com.android.chrome
VC=$OUT/videos.txt; : > $VC
# The emulator itself can die: a shade (gradient) with four colour steps did that in builds 139 to 146, with an empty shader cache.
# alive <where>: starts it again and answers "no", so that the caller repeats its step. After the fourth time the job stops.
GONE=0
alive() {
  [ "$(timeout 40 adb get-state 2>/dev/null)" = device ] && return 0
  GONE=$((GONE + 1)); echo "EMULATOR GONE $GONE: $1" | tee -a $VC
  [ $GONE -ge 4 ] && { echo "::error::The emulator died $GONE times, the last time at $1"; exit 1; }
  pkill -9 -f qemu-system; sleep 3; rm -f "$ANDROID_AVD_HOME"/test.avd/*.lock
  (nohup /usr/local/lib/android/sdk/emulator/emulator -port 5554 -avd test -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -no-snapshot > emu-$GONE.txt 2>&1 &)
  timeout 120 adb wait-for-device
  for i in $(seq 90); do [ "$(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done
  timeout 20 adb root; sleep 4; timeout 60 adb wait-for-device; sleep 5
  return 1
}
pages() { # pages <name> <route>…: a picture of each page
  local n=$1; shift
  for r in "$@"; do
    for try in 1 2; do
      timeout 30 adb shell am start -S -n $PKG/.ui.main.MainActivity --es open "$r" >/dev/null 2>&1
      sleep 5; timeout 45 adb exec-out screencap -p > "$OUT/$n-$(echo $r | tr '/' '-').png"; alive "the page $r" && break
      [ $try = 2 ] && echo "BAD $r: the emulator died two times on this page" >> $VC
    done
  done
}
AT=${GITHUB_RUN_ATTEMPT:-1}; SIZE=${VIDEO_PART:-120}
adb shell settings put secure accessibility_enabled 0
# No "What's new" page over the pictures.
SX=/data/data/$PKG/shared_prefs/settings.xml
adb shell "grep -v 'name=\"seenBuild\"' $SX | sed 's#</map>#<int name=\"seenBuild\" value=\"999999\" /></map>#' > /data/local/tmp/s.xml; cat /data/local/tmp/s.xml > $SX"
if [ "$AT" = 1 ]; then
  pages p desk/home desk/safety desk/games desk/reviewlab desk/vault desk/comfort desk/passes desk/session desk/projects desk/way study life
  # A small screen with large text.
  adb shell wm size 1080x2100; adb shell wm density 480; adb shell settings put system font_scale 1.3
  pages big desk/home desk/safety desk/games desk/vault desk/comfort desk/way
  adb shell wm size reset; adb shell wm density reset; adb shell settings put system font_scale 1.0
  # The new videos while they play.
  for v in d-safety d-games d-order; do
    for try in 1 2; do
      timeout 30 adb shell am start -S -n $PKG/.ui.video.VideoActivity --esa ids $v --es mode light >/dev/null 2>&1; ok=1
      for i in 1 2 3 4 5 6 7 8 9 10; do sleep 2; timeout 45 adb exec-out screencap -p > "$OUT/play-$v-$i.png"; alive "the video $v, picture $i" || { ok=0; break; }; done
      [ $ok = 1 ] && break
      [ $try = 2 ] && echo "BAD $v: the emulator died two times in this video" >> $VC
    done
  done
fi
if [ -s .github/videos.txt ]; then ids=$(grep -v '^#' .github/videos.txt | tr '\n' ' ')
else ids=$(cat app/src/main/assets/videos/*.txt | grep '^# ' | sed 's/^# //; s/ *|.*//' | tr '\n' ' '); fi
# The line "robot": the app opens every page and taps all its buttons (ui/video/Robot.kt). A tool has only its id in the scripts.
if echo " $ids " | grep -q " robot "; then
  SIZE=${VIDEO_PART:-90}
  bots=$(cat app/src/main/assets/videos/*.txt | grep '^# ' | awk -F'|' '{ n = NF; gsub(/[# ]/, "", $1); gsub(/ /, "", $3); r = n < 3 ? "tool/" $1 : $3; if (r != "" && r !~ /^(scene|guide|@)/ && !seen[r]++) printf "robot@%s ", r }')
  ids="$(echo " $ids " | sed 's/ robot / /') $bots"
fi
PARTS=$(( ($(echo $ids | wc -w) + SIZE - 1) / SIZE )); PART=$(( (AT - 1) % PARTS + 1 ))
todo=$(echo $ids | tr ' ' '\n' | sed -n "$(( (PART - 1) * SIZE + 1 )),$(( PART * SIZE ))p" | tr '\n' ' ')
end=$(( $(date +%s) + 1080 ))
set +x
while [ -n "$(echo $todo)" ] && [ $(date +%s) -lt $end ]; do
  alive "before the check of $todo"; part=$(echo $todo | cut -d' ' -f1-30 | tr ' ' ',')
  timeout 20 adb logcat -c; timeout 30 adb shell am start -S -n $PKG/.ui.video.VideoActivity --es check "$part" --es mode light >/dev/null 2>&1
  n0=0; still=0; : > vc.log
  while [ $(date +%s) -lt $end ]; do
    sleep 3; timeout 20 adb logcat -d -s Video:V AndroidRuntime:E > vc.new 2>/dev/null && mv vc.new vc.log
    grep -q "ALL DONE\|FATAL EXCEPTION" vc.log && break
    n=$(grep -c "Video *: \(OK\|BAD\)" vc.log); if [ "$n" = "$n0" ]; then still=$((still+1)); else still=0; fi; n0=$n; [ $still -ge 20 ] && break
  done
  grep -o "Video *: .*" vc.log | sed 's/Video *: //' > lines.txt; grep "^TAP" lines.txt >> $OUT/taps.txt; grep -v "ALL DONE\|^TAP" lines.txt >> $VC
  last=$(grep "^TAP " lines.txt | tail -1)
  seen=" $(grep -o "\(OK\|BAD\) [^ :]*" vc.log | cut -d' ' -f2 | sort -u | tr '\n' ' ')"
  rest=""; for i in $todo; do case "$seen" in *" $i "*) ;; *) rest="$rest $i";; esac; done
  # After a restart of the emulator, the rest of the list runs again. That is no fault of the app.
  if ! grep -q "ALL DONE" vc.log && [ $(date +%s) -lt $end ] && alive "the check of $rest"; then
    set -- $rest; echo "CRASH $1: [last $last] $(grep -A40 FATAL vc.log | grep "Exception\|Error\|at com.lockedin\|at [a-z0-9.]*(" | head -14 | sed 's/.*AndroidRuntime: //' | tr '\n' '|' | cut -c1-1500)" >> $VC; shift; rest="$*"
  fi
  todo=$rest
done
[ -n "$(echo $todo)" ] && echo "LEFT $todo" >> $VC
echo "part $PART of $PARTS: ok $(grep -c '^OK' $VC), bad $(grep '^BAD' $VC | cut -d' ' -f2 | sort -u | wc -l), crash $(grep -c '^CRASH' $VC), notes $(grep -c '^NOTE' $VC)" | tee -a $VC
adb pull /data/data/$PKG/cache/shots $OUT/shots >/dev/null 2>&1
set -x

# 6. Crash check.
adb logcat -d > $OUT/logcat.txt
if grep -q "FATAL EXCEPTION" $OUT/logcat.txt; then
  grep -A30 "FATAL EXCEPTION" $OUT/logcat.txt > $OUT/CRASH.txt
  echo "::error::The app crashed during the UI test. See CRASH.txt on the ui-screens branch."
fi
exit 0
