#!/usr/bin/env bash
# iOS 릴리스 앱 실행 확인 (#268): 시뮬레이터 부팅 > 설치 > 실행 > 대기 > 프로세스 살아 있음 · 크래시 보고서 없음 확인
# 사용: ios_release_smoke_launch.sh <.app 경로> <번들 ID> <대기 초> <결과 폴더>
# 결과 폴더: app-log.txt(앱 로그), crash-*.ips(크래시 보고서), first-screen.png(대기 뒤 화면)
set -uo pipefail

APP_PATH="$1"
BUNDLE_ID="$2"
LAUNCH_WAIT_SECONDS="${3:-25}"
RESULT_DIRECTORY="${4:-smoke-result}"
CRASH_REPORT_DIRECTORY="$HOME/Library/Logs/DiagnosticReports"
mkdir -p "$RESULT_DIRECTORY"

EXECUTABLE_NAME=$(/usr/libexec/PlistBuddy -c 'Print :CFBundleExecutable' "$APP_PATH/Info.plist")
# 확인 대상에 Firebase 설정이 들어갔는지 (로그로만 남김)
HAS_FIREBASE_CONFIG=false
if [ -f "$APP_PATH/GoogleService-Info.plist" ]; then HAS_FIREBASE_CONFIG=true; fi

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
  echo "::error::[ios release smoke] rejected : no available iPhone simulator"
  exit 1
fi

# 부팅 완료 대기 > 설치 (실패면 바로 실패)
xcrun simctl boot "$DEVICE_ID" 2>/dev/null || true
if ! xcrun simctl bootstatus "$DEVICE_ID" -b; then
  echo "::error::[ios release smoke] rejected : simulator boot failed"
  exit 1
fi
if ! xcrun simctl install "$DEVICE_ID" "$APP_PATH"; then
  echo "::error::[ios release smoke] rejected : app install failed"
  exit 1
fi

# 실행 (이 시점 이후의 크래시 보고서만 판정)
LAUNCH_MARKER="$RESULT_DIRECTORY/.launch-marker"
touch "$LAUNCH_MARKER"
if ! LAUNCH_OUTPUT=$(xcrun simctl launch "$DEVICE_ID" "$BUNDLE_ID"); then
  echo "::error::[ios release smoke] rejected : app launch failed"
  exit 1
fi
APP_PROCESS_ID="${LAUNCH_OUTPUT##*: }"
sleep "$LAUNCH_WAIT_SECONDS"

# 기록 남기기 (성공·실패 공통)
IS_APP_ALIVE=false
if kill -0 "$APP_PROCESS_ID" 2>/dev/null; then IS_APP_ALIVE=true; fi
xcrun simctl io "$DEVICE_ID" screenshot "$RESULT_DIRECTORY/first-screen.png" || true
xcrun simctl spawn "$DEVICE_ID" log show --last 3m --style compact \
  --predicate "process == \"$EXECUTABLE_NAME\"" > "$RESULT_DIRECTORY/app-log.txt" 2>&1 || true
HAS_CRASH_REPORT=false
while IFS= read -r CRASH_REPORT_PATH; do
  HAS_CRASH_REPORT=true
  cp "$CRASH_REPORT_PATH" "$RESULT_DIRECTORY/crash-$(basename "$CRASH_REPORT_PATH")"
done < <(find "$CRASH_REPORT_DIRECTORY" -name "${EXECUTABLE_NAME}-*.ips" -newer "$LAUNCH_MARKER" 2>/dev/null)
rm -f "$LAUNCH_MARKER"
xcrun simctl shutdown "$DEVICE_ID" || true

# 판정 2가지: 프로세스 없음, 크래시 보고서 있음
if [ "$IS_APP_ALIVE" = "false" ] || [ "$HAS_CRASH_REPORT" = "true" ]; then
  echo "::error::[ios release smoke] rejected : app crashed or exited within ${LAUNCH_WAIT_SECONDS}s (alive=${IS_APP_ALIVE}, crashReport=${HAS_CRASH_REPORT})"
  echo "----- app log (tail) -----"
  tail -n 80 "$RESULT_DIRECTORY/app-log.txt"
  head -c 6000 "$RESULT_DIRECTORY"/crash-*.ips 2>/dev/null || true
  exit 1
fi

echo "[ios release smoke] passed : $BUNDLE_ID alive after ${LAUNCH_WAIT_SECONDS}s (pid $APP_PROCESS_ID, firebaseConfig=${HAS_FIREBASE_CONFIG})"
