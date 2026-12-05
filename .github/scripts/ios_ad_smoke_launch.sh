#!/usr/bin/env bash
# 광고 경로 확인 (#231, iOS): 확인 빌드 설치 > 추적 허용 미리 답하기 > 실행 > (앱이 스스로 소식 탭 > 광고 자리 이동) > 광고 그려짐·노출 확인 > 대기 > 생존·크래시 0
# 사용: ios_ad_smoke_launch.sh <.app 경로> <번들 ID> <광고 뒤 대기 초> <결과 폴더>
# 판정 근거: 앱 로그 "[ads smoke] ..." (mobile core/config/ad-config.ts AD_SMOKE_LOG_MARKERS), 그려짐 + 노출 둘 다
# 결과 폴더: app-log.txt, ads-smoke-log.txt, ad-screen.png, after-wait.png, failure.png, crash-*.ips
set -uo pipefail

APP_PATH="$1"
BUNDLE_ID="$2"
LAUNCH_WAIT_SECONDS="${3:-25}"
RESULT_DIRECTORY="${4:-smoke-result}"
CRASH_REPORT_DIRECTORY="$HOME/Library/Logs/DiagnosticReports"
STREAM_LOG_PATH="$RESULT_DIRECTORY/log-stream.txt"
APP_LOG_PATH="$RESULT_DIRECTORY/app-log.txt"

# 앱 로그 문구
MARKER_BUILD_STARTED="[ads smoke] build started"
MARKER_CONSENT_UPDATE_FAILED="[ads smoke] consent update failed"
MARKER_CONSENT_BLOCKED="[ads smoke] consent blocked"
MARKER_TRACKING_UNANSWERED="[ads smoke] tracking unanswered"
MARKER_PREPARE_FAILED="[ads smoke] prepare failed"
MARKER_NATIVE_LOAD_FAILED="[ads smoke] native load failed"
MARKER_NATIVE_AD_SHOWN="[ads smoke] native ad shown"
MARKER_NATIVE_AD_IMPRESSION="[ads smoke] native ad impression"

AD_SEARCH_LIMIT_SECONDS=180  # 광고가 그려지고 노출될 때까지 기다리는 시간 (초)
POLL_INTERVAL_SECONDS=10

mkdir -p "$RESULT_DIRECTORY"
LOG_STREAM_PROCESS_ID=""

EXECUTABLE_NAME=$(/usr/libexec/PlistBuddy -c 'Print :CFBundleExecutable' "$APP_PATH/Info.plist")

# 가장 높은 iOS 런타임의 iPhone 시뮬레이터 1대 (화면 2개인 Duo 제외: screenshot 이 화면을 고르지 못함)
DEVICE_ID=$(xcrun simctl list devices available --json | python3 -c '
import json, re, sys
runtimes = json.load(sys.stdin)["devices"]
def version_of(name):
    return [int(number) for number in re.findall(r"\d+", name.split("SimRuntime.")[-1])]
for name in sorted((n for n in runtimes if "SimRuntime.iOS" in n), key=version_of, reverse=True):
    phones = [d for d in runtimes[name] if d["name"].startswith("iPhone") and "Duo" not in d["name"]]
    if phones:
        print(phones[0]["udid"])
        break
')
if [ -z "$DEVICE_ID" ]; then
  echo "::error::[ios ad smoke] rejected : no available iPhone simulator"
  exit 1
fi

# 앱 로그 모으기: 실행 중 받은 것 + 시뮬레이터에 남은 것 (JS console.log 는 info 수준이라 --info 필요)
refresh_app_log() {
  {
    cat "$STREAM_LOG_PATH" 2>/dev/null
    xcrun simctl spawn "$DEVICE_ID" log show --last 8m --info --style compact \
      --predicate "process == \"$EXECUTABLE_NAME\"" 2>&1
  } > "$APP_LOG_PATH"
  grep -F "[ads" "$APP_LOG_PATH" > "$RESULT_DIRECTORY/ads-smoke-log.txt" || true
}

has_log() { grep -qF -- "$1" "$APP_LOG_PATH" 2>/dev/null; }

collect_crash_reports() {
  HAS_CRASH_REPORT=false
  while IFS= read -r CRASH_REPORT_PATH; do
    HAS_CRASH_REPORT=true
    cp "$CRASH_REPORT_PATH" "$RESULT_DIRECTORY/crash-$(basename "$CRASH_REPORT_PATH")"
  done < <(find "$CRASH_REPORT_DIRECTORY" -name "${EXECUTABLE_NAME}-*.ips" -newer "$LAUNCH_MARKER" 2>/dev/null)
}

# 정리 (성공·실패 공통)
shut_down() {
  if [ -n "$LOG_STREAM_PROCESS_ID" ]; then kill "$LOG_STREAM_PROCESS_ID" 2>/dev/null || true; fi
  rm -f "$LAUNCH_MARKER"
  xcrun simctl shutdown "$DEVICE_ID" || true
}

fail() {
  xcrun simctl io "$DEVICE_ID" screenshot "$RESULT_DIRECTORY/failure.png" || true
  refresh_app_log
  collect_crash_reports
  shut_down
  echo "----- ads log -----"
  cat "$RESULT_DIRECTORY/ads-smoke-log.txt" 2>/dev/null || true
  echo "----- app log (tail) -----"
  tail -n 80 "$APP_LOG_PATH"
  head -c 6000 "$RESULT_DIRECTORY"/crash-*.ips 2>/dev/null || true
  echo "::error::[ios ad smoke] rejected : $1"
  exit 1
}

LAUNCH_MARKER="$RESULT_DIRECTORY/.launch-marker"
touch "$LAUNCH_MARKER"

# 부팅 완료 대기 > 설치
xcrun simctl boot "$DEVICE_ID" 2>/dev/null || true
if ! xcrun simctl bootstatus "$DEVICE_ID" -b; then fail "simulator boot failed"; fi
if ! xcrun simctl install "$DEVICE_ID" "$APP_PATH"; then fail "app install failed"; fi

# 추적 허용(ATT) 시스템 창은 simctl 로 누를 수 없음 > 시뮬레이터 권한 DB 에 허용을 미리 기록 (앱의 요청 코드는 그대로 실행, 창만 안 뜸)
TRACKING_DATABASE_PATH="$HOME/Library/Developer/CoreSimulator/Devices/$DEVICE_ID/data/Library/TCC/TCC.db"
if [ ! -f "$TRACKING_DATABASE_PATH" ] || ! sqlite3 "$TRACKING_DATABASE_PATH" "INSERT OR REPLACE INTO access (service, client, client_type, auth_value, auth_reason, auth_version, flags) VALUES ('kTCCServiceUserTracking', '$BUNDLE_ID', 0, 2, 4, 1, 0);"; then
  echo "::warning::[ios ad smoke] could not pre-answer tracking prompt, app continues after its own wait"
fi

# 로그 받기 시작 > 실행
xcrun simctl spawn "$DEVICE_ID" log stream --level info --style compact \
  --predicate "process == \"$EXECUTABLE_NAME\"" > "$STREAM_LOG_PATH" 2>&1 &
LOG_STREAM_PROCESS_ID=$!
sleep 3
if ! LAUNCH_OUTPUT=$(xcrun simctl launch "$DEVICE_ID" "$BUNDLE_ID"); then fail "app launch failed"; fi
APP_PROCESS_ID="${LAUNCH_OUTPUT##*: }"

# 광고 기다리기: 오류 로그·종료 확인 > 그려짐 + 노출
IS_AD_CONFIRMED=false
SEARCH_DEADLINE=$((SECONDS + AD_SEARCH_LIMIT_SECONDS))
while [ "$SECONDS" -lt "$SEARCH_DEADLINE" ]; do
  sleep "$POLL_INTERVAL_SECONDS"
  refresh_app_log
  if has_log "$MARKER_CONSENT_BLOCKED"; then fail "consent does not allow ad requests (see consent logs)"; fi
  if has_log "$MARKER_PREPARE_FAILED"; then fail "ad sdk prepare failed"; fi
  if has_log "$MARKER_NATIVE_LOAD_FAILED"; then fail "native ad load failed"; fi
  if ! kill -0 "$APP_PROCESS_ID" 2>/dev/null; then fail "app exited before the ad was shown"; fi
  if has_log "$MARKER_NATIVE_AD_SHOWN" && has_log "$MARKER_NATIVE_AD_IMPRESSION"; then
    IS_AD_CONFIRMED=true
    break
  fi
done
if [ "$IS_AD_CONFIRMED" = "false" ]; then
  has_log "$MARKER_BUILD_STARTED" || fail "no '$MARKER_BUILD_STARTED' log : not an ad smoke build or js did not start"
  fail "native ad shown + impression not logged within ${AD_SEARCH_LIMIT_SECONDS}s"
fi
xcrun simctl io "$DEVICE_ID" screenshot "$RESULT_DIRECTORY/ad-screen.png" || true

# 광고를 그린 뒤 생존 확인
sleep "$LAUNCH_WAIT_SECONDS"
if ! kill -0 "$APP_PROCESS_ID" 2>/dev/null; then fail "app exited within ${LAUNCH_WAIT_SECONDS}s after the ad"; fi
xcrun simctl io "$DEVICE_ID" screenshot "$RESULT_DIRECTORY/after-wait.png" || true
refresh_app_log
collect_crash_reports
if [ "$HAS_CRASH_REPORT" = "true" ]; then fail "crash report found"; fi
shut_down

if has_log "$MARKER_CONSENT_UPDATE_FAILED"; then
  echo "::warning::[ios ad smoke] consent update failed (ads allowed by stored consent info), see ads-smoke-log.txt"
fi
if has_log "$MARKER_TRACKING_UNANSWERED"; then
  echo "::warning::[ios ad smoke] tracking prompt stayed unanswered, see ad-screen.png"
fi
echo "----- ads log -----"
cat "$RESULT_DIRECTORY/ads-smoke-log.txt"
echo "[ios ad smoke] passed : native ad shown, alive after ${LAUNCH_WAIT_SECONDS}s (pid $APP_PROCESS_ID)"
