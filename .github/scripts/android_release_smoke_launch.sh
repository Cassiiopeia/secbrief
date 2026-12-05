#!/usr/bin/env bash
# 릴리스 APK 실행 확인 (#270): 설치 > 실행 > 대기 > 프로세스 살아 있음 · 크래시 기록 없음 확인
# 사용: android_release_smoke_launch.sh <apk 경로> <패키지 이름> <대기 초> <결과 폴더>
# 결과 폴더: logcat.txt(전체), crash-logcat.txt(crash 버퍼), first-screen.png(대기 뒤 화면)
set -uo pipefail

APK_PATH="$1"
PACKAGE_NAME="$2"
LAUNCH_WAIT_SECONDS="${3:-25}"
RESULT_DIRECTORY="${4:-smoke-result}"
mkdir -p "$RESULT_DIRECTORY"

# 부팅 완료 대기
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done

# 설치 (실패면 바로 실패)
if ! adb install -r "$APK_PATH"; then
  echo "::error::[release smoke] rejected : apk install failed"
  exit 1
fi

# 실행 (런처 화면으로 시작, 이전 로그 비움)
adb logcat -c
adb logcat -b crash -c
adb shell monkey -p "$PACKAGE_NAME" -c android.intent.category.LAUNCHER 1 > /dev/null
sleep "$LAUNCH_WAIT_SECONDS"

# 기록 남기기 (성공·실패 공통)
adb logcat -d > "$RESULT_DIRECTORY/logcat.txt"
adb logcat -b crash -d > "$RESULT_DIRECTORY/crash-logcat.txt"
adb exec-out screencap -p > "$RESULT_DIRECTORY/first-screen.png" || true

# 판정 2가지: 크래시 버퍼에 이 앱 FATAL 있음, 프로세스 없음
APP_PROCESS_ID=$(adb shell pidof "$PACKAGE_NAME" | tr -d '\r')
HAS_FATAL_CRASH=false
if grep -q "Process: $PACKAGE_NAME" "$RESULT_DIRECTORY/crash-logcat.txt"; then HAS_FATAL_CRASH=true; fi

if [ "$HAS_FATAL_CRASH" = "true" ] || [ -z "$APP_PROCESS_ID" ]; then
  echo "::error::[release smoke] rejected : app crashed or exited within ${LAUNCH_WAIT_SECONDS}s (pid='${APP_PROCESS_ID}', fatal=${HAS_FATAL_CRASH})"
  echo "----- crash buffer -----"
  cat "$RESULT_DIRECTORY/crash-logcat.txt"
  echo "----- AndroidRuntime -----"
  grep -A40 "FATAL EXCEPTION" "$RESULT_DIRECTORY/logcat.txt" | head -n 80 || true
  exit 1
fi

echo "[release smoke] passed : $PACKAGE_NAME alive after ${LAUNCH_WAIT_SECONDS}s (pid $APP_PROCESS_ID)"
