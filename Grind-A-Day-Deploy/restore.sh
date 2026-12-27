#!/usr/bin/env bash
# DB 복원
#
#   ./restore.sh --test backups/grindaday-20261202-0400.dump   # 복원 테스트: 임시 DB 컨테이너에 복원해 보고 지움 (운영 DB 는 건드리지 않음)
#   ./restore.sh backups/grindaday-20261202-0400.dump          # 운영 DB 를 이 백업 시점으로 되돌림 (확인 질문 있음)
#
# .dump (pg_dump -Fc, backup.sh 가 만드는 것) 와 .sql (pg_dump 기본 텍스트) 둘 다 받는다.
set -euo pipefail
cd "$(dirname "$0")"

usage() { echo "사용법: $0 [--test] <백업 파일>" >&2; exit 1; }
log() { printf '[%s] %s\n' "$(date '+%F %T')" "$*"; }

TEST=0
if [ "${1:-}" = "--test" ]; then TEST=1; shift; fi
FILE="${1:-}"
[ -n "$FILE" ] || usage
[ -f "$FILE" ] || { echo "오류: 파일이 없습니다: $FILE" >&2; exit 1; }

# restore_into <컨테이너> <DB 사용자> <DB 이름>
#   백업 파일을 stdin 으로 넘긴다 (컨테이너 안에 파일을 복사하지 않아도 된다)
#   ON_ERROR_STOP / --exit-on-error: 오류가 나면 그 자리에서 멈춘다. 없으면 오류를 출력만 하고 계속 진행해서
#   "복원은 끝났는데 테이블 하나가 비어 있는" 상태가 될 수 있다
restore_into() {
  case "$FILE" in
    *.sql) docker exec -i "$1" psql -q -v ON_ERROR_STOP=1 -U "$2" -d "$3" > /dev/null < "$FILE" ;;
    *)     docker exec -i "$1" pg_restore --exit-on-error --no-owner -U "$2" -d "$3" < "$FILE" ;;
  esac
}

# 테이블별 행 수 출력: 복원이 "성공"했어도 데이터가 비어 있지 않은지 눈으로 확인
#   \gexec: 앞 SELECT 결과 한 줄 한 줄을 SQL 로 다시 실행 (테이블마다 count 쿼리를 만들어 실행)
row_counts() {
  docker exec -i "$1" psql -At -F ' ' -U "$2" -d "$3" <<'SQL'
SELECT format('SELECT %L, count(*) FROM %I', tablename, tablename)
FROM pg_tables WHERE schemaname = 'public' ORDER BY tablename \gexec
SQL
}

if [ "$TEST" = 1 ]; then
  # ── 복원 테스트 ─────────────────────────────────────────────
  # 운영과 같은 PostgreSQL 이미지로 빈 컨테이너를 띄워 복원한다. 끝나면(실패해도) 지운다
  NAME="grindaday-restore-test-$$"
  IMAGE="$(docker compose config --images db 2>/dev/null || echo postgres:17-alpine)"
  # 계정 이름은 운영과 같게: .sql 백업에는 "OWNER TO grindaday" 같은 문장이 들어 있어서 그 계정이 없으면 실패한다
  LIVE_DB="$(docker compose ps -q db 2>/dev/null || true)"
  USER_NAME="grindaday"
  if [ -n "$LIVE_DB" ]; then USER_NAME="$(docker exec "$LIVE_DB" sh -c 'echo "$POSTGRES_USER"')"; fi
  trap 'docker rm -f "$NAME" > /dev/null 2>&1 || true' EXIT

  log "임시 컨테이너 $NAME ($IMAGE) 시작"
  docker run -d --name "$NAME" -e POSTGRES_PASSWORD=test -e POSTGRES_USER="$USER_NAME" -e POSTGRES_DB=grindaday "$IMAGE" > /dev/null
  # -h 127.0.0.1 (TCP): 이미지는 첫 기동 때 초기화용 임시 서버를 소켓으로만 띄웠다 내린다.
  #                     TCP 로 붙어야 "초기화가 끝난 진짜 서버"가 준비됐는지 알 수 있다
  for _ in $(seq 60); do
    docker exec "$NAME" pg_isready -q -h 127.0.0.1 -U "$USER_NAME" && break
    sleep 1
  done

  log "복원 중: $FILE"
  restore_into "$NAME" "$USER_NAME" grindaday
  log "복원 성공. 테이블별 행 수:"
  row_counts "$NAME" "$USER_NAME" grindaday | sed 's/^/  /'
  log "임시 컨테이너를 지웁니다 (운영 DB 는 그대로)"
  exit 0
fi

# ── 운영 DB 복원 ──────────────────────────────────────────────
DB="$(docker compose ps -q db)"
[ -n "$DB" ] || { echo "오류: db 컨테이너가 실행 중이 아닙니다" >&2; exit 1; }
DB_USER="$(docker exec "$DB" sh -c 'echo "$POSTGRES_USER"')"
DB_NAME="$(docker exec "$DB" sh -c 'echo "$POSTGRES_DB"')"

echo "운영 DB '$DB_NAME' 의 현재 데이터를 모두 지우고 $FILE 시점으로 되돌립니다."
echo "(되돌리기 직전 상태도 먼저 백업합니다)"
read -r -p "계속하려면 yes 입력: " answer
[ "$answer" = "yes" ] || { echo "취소했습니다."; exit 1; }

# 1) 안전장치: 지금 상태를 먼저 백업. 잘못된 파일로 복원했을 때 이걸로 다시 되돌린다
./backup.sh

# 2) api 를 멈춘다. 접속이 남아 있으면 DB 를 지울 수 없고, 복원 도중의 반쪽 데이터를 사용자가 보게 된다
log "api 중지"
docker compose stop api

# 3) DB 를 지우고 빈 DB 로 다시 만든 뒤 복원
#    접속은 postgres DB 로 한다 (지울 DB 에 붙은 채로는 그 DB 를 지울 수 없다)
#    WITH (FORCE): 남은 접속이 있으면 끊고 지운다 (PostgreSQL 13+)
log "DB 다시 만들기: $DB_NAME"
docker exec "$DB" psql -q -v ON_ERROR_STOP=1 -U "$DB_USER" -d postgres \
  -c "DROP DATABASE IF EXISTS \"$DB_NAME\" WITH (FORCE)" \
  -c "CREATE DATABASE \"$DB_NAME\" OWNER \"$DB_USER\""
log "복원 중: $FILE"
restore_into "$DB" "$DB_USER" "$DB_NAME"
row_counts "$DB" "$DB_USER" "$DB_NAME" | sed 's/^/  /'

# 4) api 다시 시작 → web 도 재시작 (nginx 는 시작할 때 api 의 IP 를 한 번만 읽는다)
log "api, web 재시작"
docker compose start api
docker compose restart web
log "복원 완료. docker compose ps 로 healthy 를 확인하세요"
