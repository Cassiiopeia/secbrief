#!/usr/bin/env bash
# 광고 경로 확인 (#231, Android): 확인 빌드 APK 설치 > 실행 > 소식 탭 > 광고 자리까지 스크롤 > 광고 그려짐 확인 > 대기 > 생존·크래시 0
# 사용: android_ad_smoke_launch.sh <apk 경로> <패키지 이름> <광고 뒤 대기 초> <결과 폴더>
# 판정 근거: 앱 로그 "[ads smoke] ..." (mobile core/config/ad-config.ts AD_SMOKE_LOG_MARKERS) + 화면의 "Test Ad" 글자 또는 노출 로그
# 결과 폴더: logcat.txt, ads-smoke-log.txt, crash-logcat.txt, ad-screen.png, ad-ui.xml, after-wait.png, failure.png, last-ui.xml
set -uo pipefail

APK_PATH="$1"
PACKAGE_NAME="$2"
LAUNCH_WAIT_SECONDS="${3:-25}"
RESULT_DIRECTORY="${4:-smoke-result}"
SCRIPT_DIRECTORY="$(cd "$(dirname "$0")" && pwd)"
LOGCAT_PATH="$RESULT_DIRECTORY/logcat.txt"
UI_DUMP_PATH="$RESULT_DIRECTORY/last-ui.xml"
DEVICE_UI_DUMP_PATH="/sdcard/ads-smoke-ui.xml"

# 앱 로그 문구
MARKER_BUILD_STARTED="[ads smoke] build started"
MARKER_CONSENT_UPDATE_FAILED="[ads smoke] consent update failed"
MARKER_CONSENT_BLOCKED="[ads smoke] consent blocked"
MARKER_PREPARE_FAILED="[ads smoke] prepare failed"
MARKER_NATIVE_AD_REQUESTED="[ads smoke] native ad requested"
MARKER_NATIVE_AD_LOADED="[ads smoke] native ad loaded"
MARKER_NATIVE_LOAD_FAILED="[ads smoke] native load failed"
MARKER_NATIVE_AD_SHOWN="[ads smoke] native ad shown"
MARKER_NATIVE_AD_IMPRESSION="[ads smoke] native ad impression"

# 화면 글자: 소식 탭 이름, Google 테스트 네이티브 광고 제목, 가리는 창의 닫기 버튼들 (공지 모달, 권한 창, 응답 없음 창의 대기)
NEWS_TAB_LABEL="소식"
TEST_AD_TEXT="Test Ad"
OVERLAY_DISMISS_LABELS=("닫기" "허용 안함" "허용 안 함" "Don't allow" "Don’t allow" "Wait")

START_WAIT_SECONDS=90        # 확인 빌드 시작 로그를 기다리는 시간 (초)
NEWS_TAB_ATTEMPT_COUNT=20    # 소식 탭 찾기 횟수 (3초 간격)
AD_SEARCH_LIMIT_SECONDS=300  # 광고를 찾는 전체 시간 (초)
SWIPES_BEFORE_REVERSE=6      # 광고가 그려진 뒤 이만큼 넘겨도 안 보이면 방향 바꿈

mkdir -p "$RESULT_DIRECTORY"
LOGCAT_PROCESS_ID=""

has_log() { grep -qF -- "$1" "$LOGCAT_PATH" 2>/dev/null; }

# 기록 남기기 (성공·실패 공통)
collect_records() {
  if [ -n "$LOGCAT_PROCESS_ID" ]; then kill "$LOGCAT_PROCESS_ID" 2>/dev/null || true; fi
  adb logcat -b crash -d > "$RESULT_DIRECTORY/crash-logcat.txt" 2>/dev/null || true
  grep -F "[ads" "$LOGCAT_PATH" > "$RESULT_DIRECTORY/ads-smoke-log.txt" 2>/dev/null || true
}

fail() {
  adb exec-out screencap -p > "$RESULT_DIRECTORY/failure.png" || true
  dump_ui || true
  collect_records
  echo "----- ads log -----"
  cat "$RESULT_DIRECTORY/ads-smoke-log.txt" 2>/dev/null || true
  echo "----- crash buffer -----"
  cat "$RESULT_DIRECTORY/crash-logcat.txt" 2>/dev/null || true
  echo "----- AndroidRuntime -----"
  grep -A40 "FATAL EXCEPTION" "$LOGCAT_PATH" | head -n 80 || true
  echo "::error::[android ad smoke] rejected : $1"
  exit 1
}

# 지금 화면의 UI 구조 받기 (움직이는 화면이면 실패할 수 있음 > 이전 dump 를 남기지 않음)
dump_ui() {
  : > "$UI_DUMP_PATH"
  adb shell rm -f "$DEVICE_UI_DUMP_PATH" > /dev/null 2>&1 || true
  timeout 30 adb shell uiautomator dump "$DEVICE_UI_DUMP_PATH" > /dev/null 2>&1 || return 1
  adb exec-out cat "$DEVICE_UI_DUMP_PATH" > "$UI_DUMP_PATH" 2>/dev/null
}

# 마지막 dump 에서 좌표 찾기: find_on_screen <--equals|--contains> <글자...>
find_on_screen() { python3 "$SCRIPT_DIRECTORY/android_ui_find.py" "$UI_DUMP_PATH" "$SCREEN_WIDTH" "$SCREEN_HEIGHT" "$@"; }

# 공지 모달·권한 창이 있으면 닫기
dismiss_overlay() {
  local center
  if center=$(find_on_screen --equals "${OVERLAY_DISMISS_LABELS[@]}"); then
    echo "[android ad smoke] dismiss overlay at $center"
    adb shell input tap $center
    sleep 2
    return 0
  fi
  return 1
}

# 화면 비율로 위아래 넘기기: swipe_list <시작 높이 %> <끝 높이 %> (느리게 밀어 관성 이동을 줄임)
swipe_list() {
  adb shell input swipe $((SCREEN_WIDTH / 2)) $((SCREEN_HEIGHT * $1 / 100)) $((SCREEN_WIDTH / 2)) $((SCREEN_HEIGHT * $2 / 100)) 800
}

fail_on_ad_error_log() {
  if has_log "$MARKER_CONSENT_BLOCKED"; then fail "consent does not allow ad requests (see consent logs)"; fi
  if has_log "$MARKER_PREPARE_FAILED"; then fail "ad sdk prepare failed"; fi
  if has_log "$MARKER_NATIVE_LOAD_FAILED"; then fail "native ad load failed"; fi
  if grep -qF "Process: $PACKAGE_NAME" "$LOGCAT_PATH" 2>/dev/null; then fail "app crashed"; fi
}

# 부팅 완료 대기 > 설치
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done
if ! adb install -r "$APK_PATH"; then
  echo "::error::[android ad smoke] rejected : apk install failed"
  exit 1
fi
# 알림 권한 창이 화면을 가리지 않게 미리 허용 (없는 API 수준이면 넘김)
adb shell pm grant "$PACKAGE_NAME" android.permission.POST_NOTIFICATIONS > /dev/null 2>&1 || true

# 화면 크기 (Override 가 있으면 마지막 줄)
read -r SCREEN_WIDTH SCREEN_HEIGHT < <(adb shell wm size | tr -d '\r' | tail -n 1 | sed -E 's/.*: *([0-9]+)x([0-9]+)/\1 \2/')
echo "[android ad smoke] screen ${SCREEN_WIDTH}x${SCREEN_HEIGHT}"

# 로그 계속 받기 (버퍼가 넘쳐 앞 로그가 사라지지 않게) > 실행
adb logcat -G 16M > /dev/null 2>&1 || true
adb logcat -c
adb logcat -b crash -c
adb logcat > "$LOGCAT_PATH" 2>&1 &
LOGCAT_PROCESS_ID=$!
adb shell monkey -p "$PACKAGE_NAME" -c android.intent.category.LAUNCHER 1 > /dev/null

# 확인 빌드 시작 로그 (없으면 플래그 없이 빌드됐거나 JS 가 못 뜸)
for ((waited = 0; waited < START_WAIT_SECONDS; waited += 3)); do
  if has_log "$MARKER_BUILD_STARTED"; then break; fi
  fail_on_ad_error_log
  sleep 3
done
has_log "$MARKER_BUILD_STARTED" || fail "no '$MARKER_BUILD_STARTED' log within ${START_WAIT_SECONDS}s"

# 소식 탭 누르기 (가리는 창은 먼저 닫음). 화면 구조를 못 받으면 딥링크로 열기
IS_NEWS_TAB_PRESSED=false
for ((attempt = 1; attempt <= NEWS_TAB_ATTEMPT_COUNT; attempt++)); do
  sleep 3
  dump_ui || continue
  if dismiss_overlay; then continue; fi
  if NEWS_TAB_CENTER=$(find_on_screen --equals "$NEWS_TAB_LABEL"); then
    echo "[android ad smoke] tap news tab at $NEWS_TAB_CENTER"
    adb shell input tap $NEWS_TAB_CENTER
    IS_NEWS_TAB_PRESSED=true
    break
  fi
done
if [ "$IS_NEWS_TAB_PRESSED" = "false" ]; then
  echo "::warning::[android ad smoke] news tab not found in ui dump, opening by deep link"
  adb shell am start -W -a android.intent.action.VIEW -d "secbrief:///news" "$PACKAGE_NAME" > /dev/null
fi
sleep 5

# 광고 찾기: 오류 로그 확인 > 그려졌으면 화면 확인 > 불러오는 중이면 기다림 > 아니면 한 번 넘김
IS_AD_CONFIRMED=false
IS_AD_TEXT_ON_SCREEN=false
SWIPE_COUNT_AFTER_SHOWN=0
SEARCH_DEADLINE=$((SECONDS + AD_SEARCH_LIMIT_SECONDS))
while [ "$SECONDS" -lt "$SEARCH_DEADLINE" ]; do
  fail_on_ad_error_log
  dump_ui || true
  if dismiss_overlay; then continue; fi
  if has_log "$MARKER_NATIVE_AD_SHOWN"; then
    if find_on_screen --contains "$TEST_AD_TEXT" > /dev/null; then IS_AD_TEXT_ON_SCREEN=true; fi
    if [ "$IS_AD_TEXT_ON_SCREEN" = "true" ] || has_log "$MARKER_NATIVE_AD_IMPRESSION"; then
      IS_AD_CONFIRMED=true
      break
    fi
    SWIPE_COUNT_AFTER_SHOWN=$((SWIPE_COUNT_AFTER_SHOWN + 1))
  elif has_log "$MARKER_NATIVE_AD_REQUESTED" && ! has_log "$MARKER_NATIVE_AD_LOADED"; then
    sleep 3
    continue
  fi
  if [ "$SWIPE_COUNT_AFTER_SHOWN" -gt "$SWIPES_BEFORE_REVERSE" ]; then swipe_list 45 65; else swipe_list 65 45; fi
  sleep 3
done
[ "$IS_AD_CONFIRMED" = "true" ] || fail "native ad not shown on screen within ${AD_SEARCH_LIMIT_SECONDS}s"

# 캡처 전에 한 번 더 넘겨 광고 칸 전체가 보이게
swipe_list 65 45
sleep 3
dump_ui || true

adb exec-out screencap -p > "$RESULT_DIRECTORY/ad-screen.png" || true
cp "$UI_DUMP_PATH" "$RESULT_DIRECTORY/ad-ui.xml" 2>/dev/null || true

# 광고를 그린 뒤 생존 확인
sleep "$LAUNCH_WAIT_SECONDS"
adb exec-out screencap -p > "$RESULT_DIRECTORY/after-wait.png" || true
APP_PROCESS_ID=$(adb shell pidof "$PACKAGE_NAME" | tr -d '\r')
adb logcat -b crash -d > "$RESULT_DIRECTORY/crash-logcat.txt"
if [ -z "$APP_PROCESS_ID" ] || grep -qF "Process: $PACKAGE_NAME" "$RESULT_DIRECTORY/crash-logcat.txt"; then
  fail "app crashed or exited within ${LAUNCH_WAIT_SECONDS}s after the ad (pid='${APP_PROCESS_ID}')"
fi
collect_records

if has_log "$MARKER_CONSENT_UPDATE_FAILED"; then
  echo "::warning::[android ad smoke] consent update failed (ads allowed by stored consent info), see ads-smoke-log.txt"
fi
echo "----- ads log -----"
cat "$RESULT_DIRECTORY/ads-smoke-log.txt"
echo "[android ad smoke] passed : native ad shown (testAdTextOnScreen=${IS_AD_TEXT_ON_SCREEN}), alive after ${LAUNCH_WAIT_SECONDS}s (pid $APP_PROCESS_ID)"
