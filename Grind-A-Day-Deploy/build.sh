#!/usr/bin/env bash
# 배포 이미지 빌드: API·Web 을 빌드용 컨테이너에서 빌드 → artifacts/ 에 모음 → 앱 이미지 2개(api, web)로 포장
#
#   ./build.sh            # 태그 = 오늘 날짜-시각 (예: 20261126-1530), latest 도 같이 붙음
#   ./build.sh v1.0.0     # 태그 지정
#
# 필요한 것은 Docker 뿐이다. JDK·Node 는 빌드용 컨테이너(build/*/Dockerfile) 안에만 있다.
# 테스트는 하지 않는다. 개발하는 곳에서 ./test.sh 를 통과한 커밋을 빌드한다.
# Windows 에서는 Git Bash 로 실행한다.
set -euo pipefail
cd "$(dirname "$0")"

API_DIR="${API_DIR:-../Grind-A-Day-API}"
WEB_DIR="${WEB_DIR:-../Grind-A-Day-Web}"
BASE_API="${BASE_API:-grindaday-base-api:1}"   # base/api/Dockerfile 을 바꾸면 숫자를 올린다
BASE_WEB="${BASE_WEB:-grindaday-base-web:1}"   # base/web/Dockerfile 을 바꾸면 숫자를 올린다
VERSION="${1:-$(date +%Y%m%d-%H%M)}"

step() { printf '\n\033[1m== %s\033[0m\n' "$*"; }

# 시작 전 점검: Docker 엔진이 꺼져 있으면 바로 멈춘다
if ! docker info > /dev/null 2>&1; then
  echo "오류: Docker 엔진에 연결할 수 없습니다. Docker Desktop 을 실행하고 'Engine running' 이 될 때까지 기다린 뒤 다시 실행하세요." >&2
  exit 1
fi

# 지난 결과물을 먼저 지운다. 남겨 두면 이번 빌드에서 없어진 파일이 이미지에 섞여 들어간다
rm -rf artifacts
mkdir -p artifacts/api artifacts/web

# docker build --output: 이미지를 만들지 않고 마지막 단계의 파일만 호스트 폴더로 꺼낸다.
# 빌드용 컨테이너에는 소스 폴더 하나만 넘긴다. Docker 소켓이나 호스트 폴더는 연결하지 않는다.
step "1/3 API 빌드 → artifacts/api/app.jar"
docker build -f build/api/Dockerfile --output type=local,dest=artifacts/api "$API_DIR"

step "2/3 Web 빌드 → artifacts/web/"
docker build -f build/web/Dockerfile --output type=local,dest=artifacts/web "$WEB_DIR"

step "3/3 이미지 빌드"
# 베이스 이미지는 없을 때만 만든다 (자주 바뀌지 않으므로)
build_base() {  # $1 = 태그, $2 = Dockerfile 폴더
  if ! docker image inspect "$1" > /dev/null 2>&1; then
    docker build -t "$1" "$2"
  fi
}
build_base "$BASE_API" base/api
build_base "$BASE_WEB" base/web

# 이미지에 "어느 커밋으로 만들었는지" 라벨을 남긴다 → docker inspect 로 나중에 추적 가능
rev() { git -C "$1" rev-parse --short HEAD 2>/dev/null || echo unknown; }

# 이 이미지가 기대하는 DB 구조 버전 = 가장 높은 Flyway 마이그레이션 번호 (V2__seed_content.sql → 2)
# 운영 DB 의 버전보다 높으면 "배포할 때 DB 구조가 바뀐다"는 뜻이다 → 배포 직전에 백업해야 한다
DB_VERSION="$(ls "$API_DIR"/src/main/resources/db/migration | sed -nE 's/^V([0-9][0-9._]*)__.*\.sql$/\1/p' | sort -V | tail -n 1)"

docker build -f app/api/Dockerfile \
  --build-arg BASE_IMAGE="$BASE_API" \
  --label "grindaday.api.revision=$(rev "$API_DIR")" \
  --label "grindaday.db.version=$DB_VERSION" \
  -t "grindaday-api:$VERSION" -t grindaday-api:latest .

docker build -f app/web/Dockerfile \
  --build-arg BASE_IMAGE="$BASE_WEB" \
  --label "grindaday.web.revision=$(rev "$WEB_DIR")" \
  -t "grindaday-web:$VERSION" -t grindaday-web:latest .

step "완료: grindaday-api:$VERSION, grindaday-web:$VERSION"
echo "실행: docker compose up -d   →  http://localhost:\${APP_PUBLISH:-80}"
