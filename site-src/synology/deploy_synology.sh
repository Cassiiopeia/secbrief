#!/usr/bin/env bash
# 시큐브리프 소개 사이트 시놀로지 배포: (데이터 갱신) > 생성 > tar·ssh 업로드(html·설정) > 공개 주소 확인
# 사용: 레포 루트에서  bash site-src/synology/deploy_synology.sh [--refresh-data]
#   --refresh-data: 앱 공개 API 에서 출처·카탈로그·이번 주 브리핑을 새로 받아 생성 (주간 갱신 때)
# 서빙: Cloudflare CNAME(DNS 전용) > DSM 리버스 프록시 443·80 > Traefik localhost:8079 > 컨테이너 secbrief-site (nginx)
# 접속 정보: 레포에 주소·포트·계정을 두지 않음 (로컬은 pro-launch 자격 synology-chan4760, Actions 는 Secret 환경변수)
# 첫 배포·compose 변경 뒤에는 NAS 에서: cd /volume1/projects/secbrief/site && sudo /usr/local/bin/docker compose -p secbrief-site up -d
set -euo pipefail

NAS_CRED="${NAS_CRED:-synology-chan4760}"
LAUNCH_CLI="${PROJECTOPS_HOME:-$HOME/.projectops}/bin/launch_cli.py"
# 컨테이너 secbrief-site 가 바인드하는 폴더 (html/, nginx.conf, security-headers.inc, docker-compose.yml)
REMOTE_DIR="/volume1/projects/secbrief/site"
SITE_URL="https://secbrief.suhsaechan.kr"

# 자격 필드 1개 읽기 (password 만 --reveal, 출력 안 함)
read_cred_field() {
  local reveal_flag=""
  [ "$1" = "password" ] && reveal_flag="--reveal"
  PYTHONIOENCODING=utf-8 python3 "$LAUNCH_CLI" cred show --name "$NAS_CRED" $reveal_flag \
    | python3 -I -c "import sys,json; print(json.load(sys.stdin)['credential'].get('$1',''))"
}
# 접속 정보: 환경변수(NAS_HOST·NAS_PORT·NAS_USER·SSHPASS, GitHub Actions) > 없으면 pro-launch 저장 자격 (로컬)
if [ -z "${NAS_HOST:-}" ]; then
  NAS_HOST="$(read_cred_field host)"
  NAS_PORT="$(read_cred_field port)"
  NAS_USER="$(read_cred_field user)"
fi
[ -n "${NAS_HOST:-}" ] && [ -n "${NAS_USER:-}" ] && [ -n "${NAS_PORT:-}" ] || { echo "[site deploy] NAS connection info not found (env or pro-launch cred '$NAS_CRED')" >&2; exit 1; }
if [ -z "${SSHPASS:-}" ] && command -v sshpass >/dev/null; then
  SSHPASS="$(read_cred_field password)"
  export SSHPASS
fi

REPO_ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT
cd "$REPO_ROOT"

# 1. (선택) 데이터 갱신 > 사이트 생성 (결과는 레포 site/, 커밋 대상)
if [ "${1:-}" = "--refresh-data" ]; then
  python3 -I site-src/fetch_site_data.py
fi
python3 site-src/build_site.py

# 2. 업로드 묶음: site/ 전체 + 서버 설정 3개
#    (시놀로지는 rsync 앱 권한 없는 계정의 ssh 경유 rsync 를 거부 > tar 로 보내고 NAS 안에서 rsync --delete)
#    (컨테이너 nginx(uid 101) 가 읽도록 a+rX, html 폴더 자체를 바꿔치기하면 바인드 마운트가 옛 폴더를 봄 > 내용만 동기화)
STAGE_DIR="$WORK_DIR/upload"
mkdir -p "$STAGE_DIR"
cp -R site "$STAGE_DIR/html"
cp site-src/synology/docker-compose.yml site-src/synology/nginx.conf site-src/synology/security-headers.inc "$STAGE_DIR"/
ARCHIVE_PATH="$WORK_DIR/site.tar.gz"
# macOS bsdtar 는 확장 속성(._ 파일)을 빼는 옵션 추가, GNU tar(Actions)는 기본값
if tar --version 2>/dev/null | grep -q bsdtar; then
  COPYFILE_DISABLE=1 tar --no-xattrs --no-mac-metadata -czf "$ARCHIVE_PATH" -C "$STAGE_DIR" .
else
  tar -czf "$ARCHIVE_PATH" -C "$STAGE_DIR" .
fi

REMOTE_APPLY_COMMAND="set -e; mkdir -p $REMOTE_DIR; cd $REMOTE_DIR; rm -rf .incoming; mkdir .incoming; tar -xzf - -C .incoming; \
mkdir -p html; rsync -rlt --delete .incoming/html/ html/; \
cp .incoming/docker-compose.yml .incoming/nginx.conf .incoming/security-headers.inc .; rm -rf .incoming; \
chmod -R a+rX html docker-compose.yml nginx.conf security-headers.inc; echo uploaded"
SSH_OPTIONS=(-p "$NAS_PORT" -o StrictHostKeyChecking=accept-new)
# NAS 가 맞는 비밀번호도 간헐적으로 거부함(Permission denied) > 최대 5회 재시도
upload_attempt=1
until { if [ -n "${SSHPASS:-}" ]; then sshpass -e ssh "${SSH_OPTIONS[@]}" "$NAS_USER@$NAS_HOST" "$REMOTE_APPLY_COMMAND"; \
        else ssh "${SSH_OPTIONS[@]}" "$NAS_USER@$NAS_HOST" "$REMOTE_APPLY_COMMAND"; fi; } < "$ARCHIVE_PATH"; do
  [ "$upload_attempt" -ge 5 ] && { echo "[site deploy] upload failed" >&2; exit 1; }
  echo "[site deploy] upload failed (attempt $upload_attempt), retrying" >&2
  upload_attempt=$((upload_attempt + 1))
  sleep 3
done

# 3. 공개 주소 확인 (html 은 바인드 마운트라 재시작 불필요, 확인 실패도 결과만 출력)
for page_path in / /features/vulnerability-alerts/ /for/privacy-officers/ /briefing/ /privacy.html /terms.html /robots.txt /sitemap.xml; do
  status_code=$(curl -s -o /dev/null -w '%{http_code}' "$SITE_URL$page_path" || true)
  echo "[site deploy] $status_code $SITE_URL$page_path"
done
echo "[site deploy] nginx.conf 만 바꿨다면 NAS 에서: sudo /usr/local/bin/docker exec secbrief-site nginx -s reload"
