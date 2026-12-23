#!/usr/bin/env bash
# 가상 휴대폰에서 "입구 → 지하 3층 → 블루투스 끊김"을 흉내 내고 저장 결과를 확인한다.
set -uo pipefail
P=com.example.parking; S=$P/.ParkingService; mkdir -p out
prefs() { adb shell cat /data/data/$P/shared_prefs/parking.xml; }
shot() { adb exec-out screencap -p > out/$1.png; }
svc() { adb shell am start-foreground-service -n $S -a "$1"; }
fail() { echo "실패: $1"; prefs; adb logcat -d -b crash | tail -40; shot fail; exit 1; }
adb root; sleep 3; adb wait-for-device
adb install -r app-debug.apk
for q in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION ACCESS_BACKGROUND_LOCATION ACTIVITY_RECOGNITION BLUETOOTH_CONNECT POST_NOTIFICATIONS; do adb shell pm grant $P android.permission.$q; done
adb shell settings put system font_scale 1.0
adb emu sensor set pressure 1013
adb shell am start -W -n $P/.MainActivity; sleep 4; shot 1-empty
adb shell pidof $P || fail "앱이 켜지지 않음"
svc drive; sleep 3
adb emu geo fix 127.0276 37.4979; sleep 4; adb emu geo fix 127.0277 37.4980; sleep 4; shot 2-drive
adb shell cmd location set-location-enabled false # 지하: GPS 끊김
adb emu sensor set pressure 1014.08; sleep 8
svc park; sleep 5; shot 3-hold
prefs | grep -q '"time"' && fail "20초가 되기 전에 저장됨"
svc drive; sleep 25
prefs | grep -q '"time"' && fail "잠깐 끊김인데 저장됨"
svc park; sleep 25
prefs | grep -q 'name="floor" value="-3"' || fail "지하 3층으로 저장되지 않음"
prefs > out/prefs.xml; shot 4-saved
adb shell am stopservice -n $S
# 걸은 경로를 넣어 지도와 안내 화면을 확인
adb shell am force-stop $P
python3 - <<'PY'
import subprocess as s
f='/data/data/com.example.parking/shared_prefs/parking.xml'
x=s.run(['adb','shell','cat',f],capture_output=True,text=True).stdout
import re
p=[(0,0)]
for i in range(48): p.append((p[-1][0]+(.7 if i<30 else 0),p[-1][1]+(0 if i<30 else .7)))
x=re.sub(r'(<string name="path">)[^<]*',lambda m:m[1]+''.join(f'{a:.2f},{b:.2f};' for a,b in p),x)
open('/tmp/p.xml','w').write(x)
PY
adb push /tmp/p.xml /data/local/tmp/p.xml
adb shell "cat /data/local/tmp/p.xml > /data/data/$P/shared_prefs/parking.xml"
adb shell am start -W -n $P/.MainActivity; sleep 3; shot 5-path
layout() { # 화면의 글자와 위치를 로그로 남긴다
  adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml > /tmp/u.xml
  echo "== $1"; python3 -c "
import re
for n in re.findall(r'<node [^>]*>',open('/tmp/u.xml').read()):
    g=lambda k:re.search(k+r'=\"([^\"]*)\"',n)[1]
    if g(' text') or g('class').endswith('.View'): print(g('bounds'),g(' text') or g('class'))"; }
layout path
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml > /tmp/u.xml
  python3 - "$1" <<'PY'
import re,sys,subprocess
for n in re.findall(r'<node [^>]*>',open('/tmp/u.xml').read()):
    if 'text="'+sys.argv[1]+'"' in n:
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n)[1])))
        subprocess.run(['adb','shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)]);sys.exit()
sys.exit('버튼 없음: '+sys.argv[1])
PY
}
tap "내 차 찾으러 가기" || fail "찾기 버튼"
sleep 2; shot 6-ask; layout ask; tap "출발" || tap "출발" || fail "출발 버튼"
sleep 3; shot 7-find; layout find
adb shell input swipe 540 1900 540 300 300; sleep 2; shot 8-setup; layout setup
adb logcat -d -b crash | grep -q "$P" && fail "앱이 멈춤"
echo "모두 통과"
