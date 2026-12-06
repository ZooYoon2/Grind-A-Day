#!/usr/bin/env bash
# 배포 이미지 빌드: API·Web 을 각 저장소에서 빌드 → artifacts/ 에 모음 → 앱 이미지 2개(api, web)로 포장
#
#   ./build.sh            # 태그 = 오늘 날짜-시각 (예: 20261126-1530), latest 도 같이 붙음
#   ./build.sh v1.0.0     # 태그 지정
#
# 빌드(①②)는 이미지 밖, 각 저장소의 도구(Gradle, npm)로 한다. 이미지는 결과물을 담기만 한다(③).
# Windows 에서는 Git Bash 로 실행한다.
set -euo pipefail
cd "$(dirname "$0")"

API_DIR="${API_DIR:-../Grind-A-Day-API}"
WEB_DIR="${WEB_DIR:-../Grind-A-Day-Web}"
BASE_API="${BASE_API:-grindaday-base-api:1}"   # base/api/Dockerfile 을 바꾸면 숫자를 올린다
BASE_WEB="${BASE_WEB:-grindaday-base-web:1}"   # base/web/Dockerfile 을 바꾸면 숫자를 올린다
VERSION="${1:-$(date +%Y%m%d-%H%M)}"

step() { printf '\n\033[1m== %s\033[0m\n' "$*"; }

# 시작 전 점검: Docker 엔진이 꺼져 있으면 ① API 테스트가 조용히 skipped 로 넘어가고 ② 마지막 이미지 빌드에서야 실패한다.
# 몇 분을 날리기 전에 바로 멈춘다.
if ! docker info > /dev/null 2>&1; then
  echo "오류: Docker 엔진에 연결할 수 없습니다. Docker Desktop 을 실행하고 'Engine running' 이 될 때까지 기다린 뒤 다시 실행하세요." >&2
  exit 1
fi

step "1/4 API 빌드 (테스트 → jar)"
# 테스트는 Docker 로 PostgreSQL 컨테이너를 띄워 검사한다.
# cleanTest: Gradle 은 소스가 그대로면 지난 테스트 결과를 재사용(up-to-date)한다. 지난번이 Docker 없이 skipped 였다면
#            그 결과까지 재사용되므로, 배포 이미지를 만들 때는 매번 테스트를 실제로 다시 돌린다.
(cd "$API_DIR" && ./gradlew cleanTest test bootJar)
# 테스트가 건너뛰어졌으면(Docker 미연결 등) 배포하지 않는다
if grep -q 'skipped="[1-9]' "$API_DIR"/build/test-results/test/*.xml; then
  echo "오류: API 테스트 일부가 skipped 입니다. Docker 연결을 확인하세요." >&2
  exit 1
fi
JAR="$(ls "$API_DIR"/build/libs/*.jar | grep -v -- '-plain.jar$')"

step "2/4 Web 빌드 (테스트 → dist)"
# VITE_API_BASE_URL=/ : 웹이 API 를 같은 주소의 /api/... 로 부르게 한다 (nginx 가 Spring 으로 넘겨줌)
# MSYS2_ENV_CONV_EXCL: Windows Git Bash 는 "/" 같은 값을 경로로 보고 "C:/Program Files/Git/" 로 바꿔 버린다.
#                      이 변수만 변환에서 빼 달라는 뜻. Linux 에서는 아무 영향 없음
(cd "$WEB_DIR" && npm ci && npm test \
  && MSYS2_ENV_CONV_EXCL=VITE_API_BASE_URL VITE_API_BASE_URL=/ npm run build)
if grep -rq "Program Files" "$WEB_DIR"/dist/assets; then
  echo "오류: 웹 빌드에 Windows 경로가 API 주소로 박혔습니다 (MSYS 경로 변환)." >&2
  exit 1
fi

step "3/4 결과물 모으기 → artifacts/"
rm -rf artifacts
mkdir -p artifacts/api artifacts/web
cp "$JAR" artifacts/api/app.jar
cp -r "$WEB_DIR"/dist/. artifacts/web/

step "4/4 이미지 빌드"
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

docker build -f app/api/Dockerfile \
  --build-arg BASE_IMAGE="$BASE_API" \
  --label "grindaday.api.revision=$(rev "$API_DIR")" \
  -t "grindaday-api:$VERSION" -t grindaday-api:latest .

docker build -f app/web/Dockerfile \
  --build-arg BASE_IMAGE="$BASE_WEB" \
  --label "grindaday.web.revision=$(rev "$WEB_DIR")" \
  -t "grindaday-web:$VERSION" -t grindaday-web:latest .

step "완료: grindaday-api:$VERSION, grindaday-web:$VERSION"
echo "실행: docker compose up -d   →  http://localhost:\${APP_PUBLISH:-80}"
