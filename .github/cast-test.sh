#!/usr/bin/env bash
# Only on a test branch: the real human voice makes a podcast and a sleep story on the emulator.
set -x
OUT=screens; PKG=com.lockedin.morning; D=/data/data/$PKG; S=$OUT/steps.txt; : > $S
( pip install -q --break-system-packages faster-whisper "av<13" > pip.txt 2>&1; echo "pip $?" >> pip.txt ) &
shot() { sleep "${2:-2}"; timeout 40 adb exec-out screencap -p > "$OUT/$1.png"; }
dump() { timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml; }
# press <text or content-desc pattern>
press() { local a=($(dump | grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 | grep -o 'bounds="[^"]*"' | grep -o '[0-9]\+' | tr '\n' ' ')); [ -z "${a[0]}" ] && { echo "not found: $1" >> $S; return 1; }; adb shell input tap $(( (a[0]+a[2])/2 )) $(( (a[1]+a[3])/2 )); }
open() { timeout 30 adb shell am start -S -n $PKG/.ui.main.MainActivity --es open "$1"; sleep ${2:-6}; }
files() { adb shell "ls $D/files/casts 2>/dev/null" | grep -c m4a; }
adb shell settings put system font_scale 1.0; adb shell wm size reset; adb shell wm density reset
adb shell am force-stop $PKG
X=$D/shared_prefs/settings.xml
cat > talks.txt <<'J'
<string name="talks">[{&quot;id&quot;:&quot;1&quot;,&quot;t&quot;:&quot;Bees&quot;,&quot;x&quot;:&quot;Bees make honey for the winter. One hive has 50,000 bees.\n\nThey dance to show the way to flowers.&quot;,&quot;m&quot;:1,&quot;r&quot;:[]}]</string></map>
J
adb push talks.txt /data/local/tmp/t.txt; adb shell "sed 's#</map>##' $X > /data/local/tmp/s2.xml; cat /data/local/tmp/s2.xml /data/local/tmp/t.txt > $X"
open settings/VOICE 8; press "Get the human voice"; sleep 1; press "Get it now"
for i in $(seq 60); do adb shell ls $D/no_backup/voice/ready 2>/dev/null | grep -q ready && break; sleep 3; done; echo "voice ready after $((i*3)) s" >> $S
adb logcat -c
open podcast; press "Your text"; sleep 1; press "Title"; adb shell input text "The%sheart"; adb shell input keyevent 4; sleep 2; press "Your notes"; sleep 1
adb shell input text "The%sheart%sis%sa%spump%swith%sfour%schambers.%sIt%sbeats%sabout%s100,000%stimes%sa%sday.%sThe%sright%sside%ssends%sblood%sto%sthe%slungs.%sThere%sthe%sblood%stakes%soxygen.%sThe%sleft%sside%ssends%sthe%sblood%sto%sthe%swhole%sbody.%sValves%sstop%sthe%sblood%sfrom%sgoing%sback.%sWhen%syou%srun,%syour%smuscles%sneed%smore%soxygen,%sso%sthe%sheart%sbeats%sfaster."
sleep 1; adb shell input keyevent 4; sleep 1; shot c1-text 1; adb shell input swipe 540 1700 540 700 300; sleep 2; press "Make the podcast[^\"]*"; t0=$(date +%s)
shot c2-making 3; adb shell input swipe 540 700 540 1700 300; shot c3-making 1; adb shell cmd statusbar expand-notifications; shot c4-note 2; adb shell cmd statusbar collapse
for i in $(seq 80); do [ "$(files)" -ge 1 ] && break; sleep 3; done; echo "podcast after $(( $(date +%s) - t0 )) s" >> $S
shot c5-ready 4; press "Play"; shot c6-play 4; shot c7-play 7
adb shell input keyevent HOME; adb shell cmd statusbar expand-notifications; shot c8-player 3; adb shell cmd statusbar collapse
adb shell dumpsys media_session | grep -A14 "lockedin-podcast" | head -20 >> $S; adb shell dumpsys activity services $PKG | grep -E "CastService|isForeground|types=" | head -6 >> $S
open stories; press "Read me this story[^\"]*"; t0=$(date +%s); shot s1-reading 6
for i in $(seq 110); do [ "$(files)" -ge 2 ] && break; sleep 3; done; echo "story after $(( $(date +%s) - t0 )) s, files $(files)" >> $S
shot s2-play 6; shot s3-play 6
adb shell dumpsys media.audio_flinger | grep -iE "active tracks|Standby: no" | head >> $S
press "Stop"
open numbers; adb shell input swipe 540 1700 540 700 300; shot n1 2; open stories 9; shot s4-list 0
open brief/now 2; shot b1-say 0; shot b2-say 5; shot b3-say 6
open melody 9; shot m1 0; press "Hear it"; shot m2 1; press "Speak"; shot m3 2; shot m4 9
open talk/1; press "Start"; shot t1 3; press "Next card"; sleep 5; press "I am done"; shot t2 3
adb shell "cat $X" | grep -E "casts|castAt|talks|numbersBest" >> $S
adb pull $D/files/casts $OUT/casts; adb logcat -d -s Human LockedIn > $OUT/human.txt; adb logcat -d -b crash > $OUT/crash.txt
wait; tail -2 pip.txt >> $S
timeout 240 python3 - <<'P' > $OUT/heard.txt 2>&1
import glob
from faster_whisper import WhisperModel
m=WhisperModel("base.en",device="cpu",compute_type="int8",cpu_threads=4)
for f in sorted(glob.glob("screens/casts/*.m4a")):
    seg,info=m.transcribe(f,language="en",beam_size=1); print("==",f,"%.1f s"%info.duration,flush=True)
    for s in seg: print("%.1f-%.1f %s"%(s.start,s.end,s.text),flush=True)
P
set +x
