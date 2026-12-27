#!/usr/bin/env bash
# guard-cost.sh <name> <apk>: what the lock service costs while nothing happens, and how fast it reacts. The app is new before and gone after.
# "cpu" = processor time of all threads of the app in ms. "wakes" = how often its main thread woke up.
P=com.lockedin.morning; N=$1; OUT=screens/guard.txt; mkdir -p screens
say() { echo "$N $*" | tee -a $OUT; }
sh() { timeout 30 adb shell "$@" | tr -d '\r'; }
adb uninstall $P >/dev/null 2>&1; adb install -r -g "$2" | tail -1
sh settings put system screen_off_timeout 1800000
settings() { # settings <extra lines>
  sh am force-stop $P; sh settings put secure accessibility_enabled 0
  cat > gs.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><boolean name="onboarded" value="true" /><boolean name="enabled" value="true" /><int name="rulesRevision" value="1" /><boolean name="lessonLock" value="false" />
<boolean name="gateEnabled" value="true" /><string name="gatedApps">com.android.settings</string><int name="seenBuild" value="999999" /><boolean name="scheduleHeadsUp" value="false" />$1</map>
X
  adb push gs.xml /data/local/tmp/gs.xml >/dev/null; U=$(sh stat -c %u /data/data/$P); D=/data/data/$P/shared_prefs
  sh "mkdir -p $D; cp /data/local/tmp/gs.xml $D/settings.xml; chown -R $U:$U $D; chmod 771 $D; chmod 660 $D/settings.xml; restorecon -R $D"
  # A new app is "stopped" until it is opened one time.
  sh am start -n $P/.ui.main.MainActivity >/dev/null; sleep 6
  for i in 1 2 3 4 5 6; do
    sh settings put secure enabled_accessibility_services $P/$P.guard.GuardService; sh settings put secure accessibility_enabled 1; sleep 5
    sh dumpsys accessibility | grep -A3 "Bound services" | grep -qi "lockedin\|Locked In" && break
    sh settings put secure enabled_accessibility_services '""'; sh settings put secure accessibility_enabled 0; sleep 2
  done
  sh dumpsys accessibility | grep -A3 "Bound services" | grep -qi "lockedin\|Locked In" && say "service connected (try $i)" || say "BAD: the service is not connected"
  sh input keyevent 224; sh input keyevent 82; sh input keyevent HOME
}
read_() { sh "p=\$(pidof $P); echo \$(cat /proc/\$p/task/*/schedstat | awk '{s+=\$1} END {printf \"%d\", s/1000000}') \$(grep ^voluntary /proc/\$p/task/\$p/status | tr -dc 0-9) \$p"; }
part() { # part <name> <seconds>
  local a=($(read_)); sleep $2; local b=($(read_))
  [ "${a[2]}" = "${b[2]}" ] && say "$1 ${2}s: cpu $((b[0] - a[0])) ms, wakes $((b[1] - a[1]))" || say "$1: BAD, the process changed (${a[2]} ${b[2]})"
}
locked() { sh dumpsys activity activities | grep -m1 -i ResumedActivity | grep -q LockActivity; }
settings ""; sleep 35
[ -n "$(sh pidof $P)" ] || say "BAD: the service does not run"
part home 90
sh input keyevent 223; sleep 12; part dark 90
sh input keyevent 224; sh input keyevent 82; sh input keyevent HOME; sleep 25
t=$(date +%s%N); sh am start -a android.settings.SETTINGS >/dev/null
for i in $(seq 60); do locked && break; sleep 0.2; done
locked && say "gate after $(( ($(date +%s%N) - t) / 1000000 )) ms" || say "gate: BAD, not shown"
sleep 3; locked && say "gate still there after 3 s" || say "gate: BAD, gone: $(sh dumpsys activity activities | grep -i -m1 ResumedActivity)"
timeout 30 adb exec-out screencap -p > screens/guard-$N-gate.png
# A block that starts on a full minute, while the home screen is open.
m=$(sh date +%H:%M | awk -F: '{print ($1 * 60 + $2 + 2) % 1440}')
settings "<string name=\"focusSchedules\">[{&quot;id&quot;:&quot;t&quot;,&quot;name&quot;:&quot;CIBLOCK&quot;,&quot;start&quot;:$m,&quot;end&quot;:$(( (m + 60) % 1440 )),&quot;days&quot;:127,&quot;on&quot;:true}]</string>"
sh dumpsys notification --noredact | grep -q "blocked until" && say "block: BAD, it is there before its time"
for i in $(seq 700); do sh dumpsys notification --noredact | grep -q "blocked until" && break; sleep 0.2; done
say "block seen at $(sh date +%H:%M:%S), planned $(printf %02d:%02d:00 $((m / 60)) $((m % 60)))"
sh am start -a android.settings.SETTINGS >/dev/null; sleep 4; locked && say "block holds: OK" || say "block holds: BAD"
timeout 30 adb exec-out screencap -p > screens/guard-$N-block.png
adb logcat -d | grep -A12 "FATAL EXCEPTION" | head -20 | tee -a $OUT
sh settings put secure accessibility_enabled 0; adb uninstall $P >/dev/null
