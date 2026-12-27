#!/usr/bin/env bash
# 테스트: API·Web. 개발하는 곳에서 돌리고, 통과한 커밋만 main 에 올린다
#
#   ./test.sh
#
# 필요한 것: JDK 25, Node, Docker 엔진. API 테스트가 임시 PostgreSQL 컨테이너를 띄웠다가 지운다 (운영 DB 는 쓰지 않음)
# 배포하는 곳에서는 돌리지 않는다. 이미지는 build.sh 가 테스트 없이 만든다.
# Windows 에서는 Git Bash 로 실행한다.
set -euo pipefail
cd "$(dirname "$0")"

API_DIR="${API_DIR:-../Grind-A-Day-API}"
WEB_DIR="${WEB_DIR:-../Grind-A-Day-Web}"

step() { printf '\n\033[1m== %s\033[0m\n' "$*"; }

# Docker 엔진이 꺼져 있으면 API 테스트가 조용히 skipped 로 넘어간다. 먼저 확인하고 멈춘다
if ! docker info > /dev/null 2>&1; then
  echo "오류: Docker 엔진에 연결할 수 없습니다. Docker Desktop 을 실행하고 'Engine running' 이 될 때까지 기다린 뒤 다시 실행하세요." >&2
  exit 1
fi

# 로캘이 UTF-8 이 아닌 Linux 에서는 한글 테스트 이름 때문에 Kotlin 컴파일이 실패한다
if [ "$(locale charmap 2>/dev/null || true)" != "UTF-8" ]; then export LC_ALL=C.UTF-8; fi

step "1/2 API 테스트"
# cleanTest: Gradle 은 소스가 그대로면 지난 테스트 결과를 재사용(up-to-date)한다. 지난번이 Docker 없이 skipped 였다면
#            그 결과까지 재사용되므로, 매번 실제로 다시 돌린다.
(cd "$API_DIR" && ./gradlew cleanTest test)
if grep -q 'skipped="[1-9]' "$API_DIR"/build/test-results/test/*.xml; then
  echo "오류: API 테스트 일부가 skipped 입니다. Docker 연결을 확인하세요." >&2
  exit 1
fi

step "2/2 Web 테스트"
(cd "$WEB_DIR" && npm ci && npm test)

step "통과: 이 커밋을 main 에 올려도 됩니다"
