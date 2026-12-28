# DB 백업 — 이 프로젝트의 백업·복원 운영

운영 DB(Deploy compose 의 `db`)를 `pg_dump`로 백업하고 복원하는 방법입니다.

- 스크립트: `Grind-A-Day-Deploy/backup.sh`, `Grind-A-Day-Deploy/restore.sh`
- 결정 기록: [decisions.md D-007](../design/decisions.md#d-007-db-백업은-pg_dump-논리-백업부터)
- 개념 공부 노트 (3-2-1, RPO/RTO, 방식 비교, PITR): 작업 공간 `Grind-A-Day/docs/db-backup.md`, `Grind-A-Day/docs/db-backup-pitr.md` (저장소 밖)

---

## 3-2-1 기준 현재 상태

| 규칙 | 지금 | 설정 |
|---|---|---|
| 사본 ① 원본 | `pgdata` 볼륨 (Docker Desktop 가상 디스크 안) | — |
| 사본 ② | `Grind-A-Day-Deploy/backups/*.dump` (같은 PC) | `BACKUP_DIR` |
| 사본 ③ 오프사이트 | 클라우드 동기화 폴더나 다른 디스크로 복사 | `BACKUP_COPY_DIR` (**직접 설정해야 함**) |
| 2 매체 | ①② 는 같은 PC → 사실상 같은 매체. ③을 설정해야 충족 | |
| 0 오류 | `./restore.sh --test` 를 주기적으로 실행 | |

`BACKUP_COPY_DIR`을 설정하지 않으면 **3-2-1 중 "3"만 겨우 채운 상태**입니다. PC가 고장 나면 원본과 백업이 같이 사라집니다.


지금 RPO 는 최대 24시간입니다 (하루 1번 백업). V3 부터 다시 만들 수 없는 **학습 기록이 DB 에 저장됩니다.** 하루 1번 자동 백업과 `BACKUP_COPY_DIR`을 실제로 켜 두어야 하고, 하루치 기록을 잃는 것도 곤란해지면 PITR 을 검토합니다(D-007).

## 이 프로젝트에 적용한 것

```
backup.sh
  docker compose exec -T db  pg_dump -Fc ──stdout──▶ backups/grindaday-<날짜>.dump.part
                             pg_restore --list ◀──── 목차를 읽을 수 있나 (잘린 파일 검사)
  .part → .dump 로 이름 변경 (중간에 실패하면 .part 를 지움)
  BACKUP_COPY_DIR 가 있으면 사본 복사
  BACKUP_KEEP_DAYS 보다 오래된 grindaday-*.dump 삭제

restore.sh --test <파일>
  임시 postgres 컨테이너 ◀── 복원 ── 테이블별 행 수 출력 ── 컨테이너 삭제   (운영 DB 그대로)

restore.sh <파일>
  "yes" 확인 → backup.sh (지금 상태 먼저 백업) → api 중지
  → DB DROP / CREATE → 복원 → 행 수 출력 → api 시작 → web 재시작
```

### 명령

```bash
# Grind-A-Day-Deploy/  (Windows 는 Git Bash)
./backup.sh                                      # 백업 1개 만들기
ls -lh backups/
./restore.sh --test backups/grindaday-20261202-143936.dump   # 복원 테스트
./restore.sh backups/grindaday-20261202-143936.dump          # 운영 DB 되돌리기
```

복원 테스트 결과 예 (2026-12-02, 테이블 이름 정리 [D-008](../design/decisions.md) 전이라 예전 이름):

```
[2026-12-02 14:39:39] 복원 성공. 테이블별 행 수:
  collection_items 900
  collections 30
  explanations 6300
  flyway_schema_history 2
  items 900
  question_items 8100
  questions 8100
  study_policies 1
```

### 설정 (`.env`, 모두 선택)

| 변수 | 기본 | 뜻 |
|---|---|---|
| `BACKUP_DIR` | `backups` | 백업 폴더. `.gitignore`로 커밋 제외 |
| `BACKUP_KEEP_DAYS` | `14` | 이보다 오래된 백업 삭제 |
| `BACKUP_COPY_DIR` | (없음) | 사본을 하나 더 둘 곳. 3-2-1의 오프사이트. 예: Google Drive 데스크톱 앱 폴더 `/g/내 드라이브/grindaday-backups` |

### 스크립트에서 눈여겨볼 부분

| 코드 | 이유 | 없으면 |
|---|---|---|
| `exec -T` | TTY 를 붙이지 않음 | TTY 가 줄바꿈을 바꿔서 바이너리 dump 가 깨짐 |
| `sh -c '... "$POSTGRES_USER" ...'` (작은따옴표) | 변수를 **컨테이너 안에서** 풀게 함 | 호스트의 빈 변수로 풀려서 접속 실패. 호스트가 DB 비밀번호를 몰라도 되는 이유이기도 함 |
| `.part`로 쓰고 끝나면 `mv` | 완성된 파일만 `.dump` 이름을 가짐 | 디스크가 꽉 차서 중간에 멈춘 파일이 정상 백업처럼 보임 |
| `pg_restore --list` | 파일 끝까지 목차를 읽을 수 있는지 확인 | 잘린 파일을 모르고 보관 |
| 복원 전 `./backup.sh` | 엉뚱한 파일로 복원했을 때 되돌릴 길 | 복원 실수가 곧 데이터 유실 |
| 복원 전 `stop api` | DB 를 지우려면 접속이 없어야 함. 사용자가 반쪽 데이터를 보지 않음 | `DROP DATABASE` 실패, 또는 복원 중 500 에러 |
| `--exit-on-error`, `ON_ERROR_STOP=1` | 오류가 나면 바로 멈춤 | 오류를 출력만 하고 계속 진행해서 "끝났는데 테이블 하나가 빈" 상태 |
| `--test`의 임시 계정 이름을 운영과 같게 | plain `.sql`에는 `OWNER TO grindaday`가 들어 있음 | `role "grindaday" does not exist` (실제로 겪음) |

## 자동 실행 (하루 1번)

스크립트가 있어도 사람이 기억해서 돌리면 언젠가 빠집니다. 스케줄러에 맡깁니다.

### Linux 서버 — cron

```bash
crontab -e
# 매일 새벽 4시. 로그는 backups/ 에 (같이 커밋 제외)
0 4 * * * cd /srv/Grind-A-Day-Deploy && ./backup.sh >> backups/backup.log 2>&1
```

### Windows PC — 작업 스케줄러

1. 작업 스케줄러 → **기본 작업 만들기** → 이름 `GrindADay DB 백업` → 매일, PC 를 켜 두는 시각(예: 21:00)
2. 동작: 프로그램 시작
   - 프로그램: `C:\Program Files\Git\bin\bash.exe`
   - 인수: `-lc "./backup.sh >> backups/backup.log 2>&1"`
   - 시작 위치: `D:\Grind-A-Day\Grind-A-Day-Deploy`
3. 만든 작업의 속성 → 설정 → **"예약된 시작 시간을 놓친 경우 가능한 대로 빨리 작업 시작"** 체크 (PC 가 꺼져 있던 날도 다음에 켜면 실행)
4. 바로 실행해 보고 `backups/backup.log`를 확인

Docker Desktop 이 꺼져 있으면 실패합니다. 실패는 로그에 남습니다.

### 실패를 알아차리기

cron 은 실패해도 아무에게도 알리지 않습니다. 백업이 몇 주째 안 돌고 있었다는 사실을 복원하려는 날 알게 되는 경우가 많습니다. 그래서 실무에서는

- 백업이 **성공했을 때** 외부 서비스(healthchecks.io 같은 "dead man's switch")에 신호를 보내고, 신호가 끊기면 그쪽이 알림을 보내게 합니다.
- 지금은 가끔 `ls -lt backups/ | head`로 최근 파일 날짜를 보는 것으로 충분합니다.

## 복원 훈련 — 정기적으로

| 주기 | 할 일 |
|---|---|
| 매달 1번 | `./restore.sh --test <가장 최근 백업>` → 행 수가 예상과 맞는지 |
| 사본 위치를 바꿨을 때 | `BACKUP_COPY_DIR`의 파일로도 `--test` (오프사이트 사본이 실제로 쓸 수 있는지) |
| 마이그레이션(`V*.sql`)을 추가한 뒤 | 백업 → `--test` → `flyway_schema_history` 행 수가 늘었는지 |

`restore.sh`(운영 복원)는 실제 사고 때만 씁니다. 연습은 `--test`로 합니다.

## 흔한 실수

- **백업 폴더를 커밋하기.** 백업에는 데이터 전체가 들어 있습니다. `backups/`는 `.gitignore`에 있습니다. 앞으로 사용자 데이터가 생기면 오프사이트 사본은 **암호화**도 검토합니다 (예: `gpg -c`, rclone crypt).
- **`docker compose down -v`를 습관적으로 쓰기.** `-v`는 볼륨까지 지웁니다. 지우기 전에 `./backup.sh`부터 합니다.
- **백업만 하고 복원은 안 해 보기.** 위 "복원 훈련".
- **개발 DB 와 헷갈리기.** API 저장소의 `docker-compose.yml`(개발 DB)과 Deploy 저장소의 운영 DB 는 볼륨이 따로입니다. `backup.sh`는 운영 compose 의 db 만 백업합니다.

## 직접 확인해 보기

```bash
cd Grind-A-Day-Deploy
./backup.sh
docker compose exec -T db pg_restore --list < backups/<파일>.dump | head -30   # 백업 안의 목차
./restore.sh --test backups/<파일>.dump
# 일부러 망가뜨린 파일은 어떻게 되나
head -c 100000 backups/<파일>.dump > /tmp/broken.dump && ./restore.sh --test /tmp/broken.dump
```
