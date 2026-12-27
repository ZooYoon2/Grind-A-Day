# 배포 — WEB · WAS · DB 컨테이너 분리

배포용 Docker 파일은 별도 저장소 **`Grind-A-Day-Deploy`**에 있습니다. 웹과 API의 빌드 결과물을 **둘 다** 쓰기 때문에, 어느 한쪽 저장소에 두지 않습니다 (저장소끼리 서로의 파일에 의존하지 않는다는 규칙).

## 한눈에 보기

```
[개발하는 곳]  test.sh 통과 ──▶ main 에 push
                                   │
[배포하는 곳]  build.sh            ▼
Grind-A-Day-API ─▶ 빌드용 컨테이너(JDK)  ─▶ artifacts/api/app.jar ─▶ grindaday-api:<버전>  (FROM grindaday-base-api:1)
Grind-A-Day-Web ─▶ 빌드용 컨테이너(Node) ─▶ artifacts/web/        ─▶ grindaday-web:<버전>  (FROM grindaday-base-web:1)
```

| 이미지 | 내용 | 언제 다시 빌드 |
|---|---|---|
| `grindaday-base-api:1` | Ubuntu 24.04 + JRE 25 + `app` 계정 | JRE·OS가 바뀔 때만 (태그 숫자를 올림) |
| `grindaday-base-web:1` | Ubuntu 24.04 + nginx | nginx·OS가 바뀔 때만 |
| `grindaday-api:<버전>` | base-api + `app.jar` | 배포할 때마다 |
| `grindaday-web:<버전>` | base-web + `dist/` + `nginx.conf` | 배포할 때마다 |

| 단계 | 하는 곳 | 실제 Linux 서버에 비유하면 |
|---|---|---|
| ① 빌드 환경 | 빌드용 컨테이너 (`build/*/Dockerfile`의 Gradle, npm). 결과물만 꺼내고 사라진다 | CI 서버에서 빌드 |
| ② 빌드 결과물 생성 | `app.jar`, `dist/` | 배포할 파일 |
| ③ 실행 환경에 넣기 | `app/*/Dockerfile`이 베이스 위에 COPY | 서버에 scp로 업로드 |
| ④ 실행 | 컨테이너 시작 (`java -jar`, `nginx`) | systemd가 서비스 시작 |

## 테스트와 빌드를 나눈 이유

| | `test.sh` | `build.sh` |
|---|---|---|
| 돌리는 곳 | 개발하는 곳 | 배포하는 곳 |
| 필요한 것 | JDK 25, Node, Docker | Docker만 |
| 하는 일 | API·Web 테스트 | jar, dist, 이미지 만들기 |
| DB | 임시 PostgreSQL 컨테이너 (끝나면 지움) | 쓰지 않음 |

- API 테스트는 Testcontainers로 PostgreSQL을 띄우므로 Docker를 조작할 수 있어야 합니다. 빌드용 컨테이너 안에서 테스트하려면 호스트의 Docker 소켓을 넘겨야 하는데, 소켓을 가진 컨테이너는 호스트의 모든 것을 다룰 수 있습니다. 테스트를 밖으로 빼면 소켓을 넘길 이유가 없습니다.
- 빌드 중에는 Gradle 플러그인과 npm 패키지의 설치 스크립트처럼 **남이 만든 코드**가 실행됩니다. 컨테이너 안에서 돌리면 배포하는 곳의 파일과 비밀번호에 닿지 않습니다.
- 빌드용 컨테이너가 받는 파일은 `build/*/Dockerfile.dockerignore`에서 연 것뿐입니다. 전부 막고 필요한 것만 여는 방식이라, `config/`나 `.env`가 폴더에 있어도 넘어가지 않습니다. 인터넷은 라이브러리를 받아야 해서 열려 있습니다.
- **`build.sh`는 테스트 여부를 확인하지 않습니다.** 테스트를 통과한 커밋만 `main`에 올리는 것이 약속입니다.
- 정한 과정은 [decisions.md D-010](../design/decisions.md#d-010-테스트와-배포용-빌드를-나누고-빌드는-컨테이너-안에서).

## 컨테이너 구성 — 3계층 (WEB – WAS – DB)

```
                          ┌──▶ api-1 :8080 ─┐
브라우저 ──▶ web :80 ──────┼──▶ api-2 :8080 ─┼──▶ db :5432 (PostgreSQL, pgdata 볼륨)
           nginx          └──▶ api-3 :8080 ─┘
           ├─ /      → 정적 파일 (dist)
           └─ /api   → upstream "api" 로 분산 (로드밸런서)
```

- **web (nginx):** 바깥에 여는 유일한 포트(80)입니다. 정적 파일을 내려주고, `/api`는 api 컨테이너로 넘깁니다. 화면과 API가 같은 출처라서 CORS가 필요 없습니다.
- **api (Spring Boot):** 호스트로 포트를 열지 않습니다. 같은 compose 네트워크의 web만 접속할 수 있습니다. 같은 이미지로 여러 개를 띄울 수 있습니다.
- **db (PostgreSQL):** 역시 바깥에 포트를 열지 않습니다. 앱을 새로 배포해도 데이터는 볼륨에 남습니다.
- **컨테이너 하나에 프로세스 하나입니다.** 그래서 시작 스크립트 없이 `java`나 `nginx`가 바로 PID 1이 됩니다. `docker stop`의 SIGTERM도 바로 받아서 처리 중인 요청을 마무리하고 종료합니다.

### 왜 나눴나 (한 컨테이너에 nginx + Spring을 넣었던 이전 구성과 비교)

| | 한 컨테이너 (이전) | 분리 (지금) |
|---|---|---|
| API만 늘리기 | 불가 (nginx도 같이 늘어남) | `--scale api=3` |
| 로드밸런서 | 둘 자리가 없음 | web의 nginx가 맡음 |
| 웹만 고쳤을 때 | 컨테이너 전체 재시작 (Spring도) | web만 교체 |
| 프로세스 감시 | 시작 스크립트로 직접 관리 | Docker가 컨테이너마다 관리 |

## 실행

```bash
# Grind-A-Day-Deploy/  (Windows는 Git Bash)
cp .env.example .env              # DB_PASSWORD 채우기
bash build.sh                     # 빌드용 컨테이너에서 jar, dist → artifacts/ → 이미지 4개(베이스는 처음 한 번). 테스트는 안 함
docker compose up -d
docker compose ps                 # db, api, web 모두 (healthy)
curl -i http://localhost/api/meta # nginx 경유 API. 응답 헤더 X-Upstream = 처리한 api 컨테이너 주소
# 브라우저: http://localhost
```

| 하고 싶은 것 | 명령 |
|---|---|
| 로그 | `docker compose logs -f api` / `docker compose logs -f web` |
| API 3대로 늘리기 | `docker compose up -d --scale api=3` → `docker compose restart web` |
| 분산 확인 | `for i in 1 2 3 4 5 6; do curl -s -o /dev/null -D - http://localhost/api/meta \| grep -i x-upstream; done` |
| 컨테이너 안 보기 | `docker compose exec api bash` / `docker compose exec web bash` |
| 이미지가 어느 커밋인지 | `docker inspect grindaday-api:latest --format '{{json .Config.Labels}}'` |
| 이미지가 기대하는 DB 버전 | `docker inspect grindaday-api:latest --format '{{index .Config.Labels "grindaday.db.version"}}'` |
| 운영 DB의 지금 버전 | `docker compose exec db psql -U grindaday -Atc "select version from flyway_schema_history where success and version is not null order by installed_rank desc limit 1"` |
| 롤백 | `.env`에 `APP_VERSION=<이전 태그>` → `docker compose up -d` |
| DB 백업 / 복원 테스트 | `./backup.sh` / `./restore.sh --test backups/<파일>` ([backup.md](../db/backup.md)) |
| 베이스 다시 빌드 | `base/*/Dockerfile` 수정 → `build.sh`의 `BASE_API`/`BASE_WEB` 숫자 올림 → `bash build.sh` |

## 로드밸런서 동작 (`app/web/nginx.conf`)

- `upstream api { server api:8080; }`: compose 서비스 이름 `api`를 Docker 내장 DNS가 컨테이너 IP들로 바꿔 줍니다. IP가 여럿이면 nginx가 돌아가며 보냅니다(라운드 로빈).
- `max_fails=3 fail_timeout=30s`: 30초 안에 3번 실패한 서버는 30초 동안 빼고 보냅니다. 요청을 보내 보고 실패를 세는 **수동 헬스 체크**입니다. 주기적으로 먼저 찔러 보는 능동 헬스 체크는 무료 nginx에는 없습니다 (HAProxy, Traefik, AWS ALB에는 있음).
- `proxy_next_upstream error timeout http_502 http_503`: 보낸 서버가 실패하면 다른 서버로 한 번 더 보냅니다. POST처럼 두 번 실행되면 안 되는 요청은 재시도하지 않습니다.
- `least_conn;` / `ip_hash;`: 주석을 풀면 분산 방식이 바뀝니다.

## 주의할 점

- **nginx는 `api` 이름을 시작할 때 한 번만 IP로 바꿉니다.** 나중에 `--scale`로 늘리거나 줄이면 `docker compose restart web`을 해야 새 목록을 읽습니다.
- **API 여러 대로 처음 띄우기:** 콘텐츠 초기 데이터도 Flyway 마이그레이션(`V2`)이라, 빈 DB 에 api 여러 대가 동시에 떠도 DB 잠금 덕분에 한 대만 넣습니다. (예전 `ContentSeeder` 방식에서는 기본키 충돌이 났습니다 — [decisions.md D-004](../design/decisions.md#d-004-콘텐츠-초기-데이터를-flyway-마이그레이션으로))
- **헬스체크:** api 컨테이너는 15초마다 `GET /api/health`로 검사합니다. 파일·DB 를 보지 않고 바로 응답하는 주소라 "이 컨테이너의 앱이 살아서 요청을 받는다"만 확인합니다([decisions.md D-006](../design/decisions.md#d-006-헬스체크는-db-를-안-거치는-apihealth로)). 첫 기동의 마이그레이션 시간 때문에 `start_period: 90s` 동안은 실패를 세지 않습니다. web 은 api 가 healthy 가 된 뒤 뜹니다.
- **DB 구조가 바뀌는 배포:** 이미지의 DB 버전이 운영 DB보다 높으면, 새 api가 뜨면서 Flyway가 구조를 바꿉니다. 배포 직전에 `./backup.sh`를 실행합니다. 이미지만 이전 태그로 되돌려도 **DB 구조는 되돌아가지 않으므로**, 그때는 백업 복원까지 필요할 수 있습니다.
- **마이그레이션 파일은 고치지 않기:** 운영 DB 에 적용된 `V*.sql`이 바뀐 이미지를 올리면 체크섬 불일치로 api 가 뜨지 않습니다 ([content-pipeline.md](../db/content-pipeline.md#콘텐츠를-바꾸는-법)).
- **줄바꿈:** 컨테이너 안에서 쓰는 파일은 `.gitattributes`로 LF를 강제합니다.
- **Git Bash 경로 변환:** Windows Git Bash는 `VITE_API_BASE_URL=/`를 `C:/Program Files/Git/`로 바꿔 버립니다. `build.sh`는 이 값을 빌드용 컨테이너 안에서 정하므로 영향이 없습니다. 웹을 Git Bash에서 직접 빌드할 때만 조심합니다.
- **CPU 아키텍처:** 이미지는 빌드한 PC의 아키텍처(Windows PC는 x86_64)로 만들어집니다. ARM 서버에 올리려면 `docker buildx build --platform linux/arm64 ...`로 따로 빌드해야 합니다.
- **DB 데이터:** 볼륨은 백업이 아닙니다. `docker compose down -v`는 볼륨까지 지웁니다. 지우기 전, 그리고 매일 `./backup.sh` ([backup.md](../db/backup.md)).
- **DB 비밀번호:** `DB_PASSWORD`는 DB 볼륨이 처음 만들어질 때만 적용됩니다.

## 앞으로 (실무 흐름)

지금은 PC에서 이미지를 만들고 그 PC에서 실행합니다. 실무에서는 다음처럼 바꿉니다.

1. GitHub Actions가 `test.sh`와 `build.sh`를 차례로 돌리고, 이미지를 레지스트리(GHCR)에 push합니다.
2. 서버는 빌드하지 않고 `docker compose pull && docker compose up -d`만 실행합니다.
