#!/usr/bin/env bash
# DB 논리 백업: 운영 compose 의 db 컨테이너에서 pg_dump → backups/ 에 날짜별 파일
#
#   ./backup.sh                 # backups/grindaday-20261202-0400.dump 생성 + 오래된 백업 정리
#
# 설정 (.env 또는 환경 변수, 모두 선택):
#   BACKUP_DIR=backups          # 백업을 둘 폴더 (같은 PC)
#   BACKUP_KEEP_DAYS=14         # 이보다 오래된 백업 파일은 지운다
#   BACKUP_COPY_DIR=            # 사본을 하나 더 둘 폴더 — 다른 디스크, 클라우드 동기화 폴더 등 (3-2-1 규칙의 "1")
#
# 매일 자동 실행: Linux 는 cron, Windows 는 작업 스케줄러 (Grind-A-Day-API/docs/db/backup.md)
# 복원: ./restore.sh
set -euo pipefail
cd "$(dirname "$0")"

# .env 에서 BACKUP_* 값만 읽는다 (DB 비밀번호는 필요 없다: 컨테이너 안에서 로컬 접속하므로)
if [ -f .env ]; then
  while IFS='=' read -r key value; do
    if [ -z "${!key:-}" ]; then export "$key=$value"; fi   # 이미 환경 변수로 준 값이 우선
  done < <(grep -E '^BACKUP_[A-Z_]+=' .env | tr -d '\r')
fi
BACKUP_DIR="${BACKUP_DIR:-backups}"
BACKUP_KEEP_DAYS="${BACKUP_KEEP_DAYS:-14}"
BACKUP_COPY_DIR="${BACKUP_COPY_DIR:-}"

log() { printf '[%s] %s\n' "$(date '+%F %T')" "$*"; }

if ! docker compose ps --status running db --quiet | grep -q .; then
  log "오류: db 컨테이너가 실행 중이 아닙니다 (docker compose up -d db)" >&2
  exit 1
fi

mkdir -p "$BACKUP_DIR"
FILE="$BACKUP_DIR/grindaday-$(date +%Y%m%d-%H%M%S).dump"
TMP="$FILE.part"
trap 'rm -f "$TMP"' EXIT   # 중간에 실패하면 반쪽짜리 파일을 남기지 않는다

# pg_dump 옵션
#   -Fc        custom 포맷: 압축됨, pg_restore 로 테이블 하나만 골라 복원 가능
#   --no-owner 복원할 때 원래 소유자 계정이 없어도 되게 (다른 서버·계정으로 옮길 때)
# 작은따옴표: $POSTGRES_USER 는 호스트가 아니라 컨테이너 안에서 풀린다 (db 서비스의 environment 값)
# -T: TTY 를 붙이지 않는다. 붙이면 바이너리 출력이 깨진다
log "백업 시작 → $FILE"
docker compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc --no-owner' > "$TMP"

# 파일이 온전한지 확인: 목차를 읽을 수 있어야 한다 (잘린 파일이면 여기서 실패)
docker compose exec -T db pg_restore --list < "$TMP" > /dev/null
mv "$TMP" "$FILE"
log "완료 ($(du -h "$FILE" | cut -f1))"

if [ -n "$BACKUP_COPY_DIR" ]; then
  mkdir -p "$BACKUP_COPY_DIR"
  cp "$FILE" "$BACKUP_COPY_DIR/"
  log "사본 → $BACKUP_COPY_DIR/"
fi

# 보관 기간이 지난 백업 삭제 (이 스크립트가 만든 이름 형식만 대상)
for dir in "$BACKUP_DIR" ${BACKUP_COPY_DIR:+"$BACKUP_COPY_DIR"}; do
  find "$dir" -maxdepth 1 -name 'grindaday-*.dump' -mtime +"$BACKUP_KEEP_DAYS" -print -delete \
    | sed 's/^/  삭제: /'
done
