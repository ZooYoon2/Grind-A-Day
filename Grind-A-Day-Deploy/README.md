# Grind-A-Day-Deploy

Grind-A-Day의 웹과 API를 Docker 이미지로 묶어 배포하는 저장소입니다. 구성은 WEB(nginx) – WAS(Spring Boot) – DB(PostgreSQL) 3계층입니다.

| 폴더/파일 | 역할 |
|---|---|
| `base/api/Dockerfile` | 베이스 `grindaday-base-api:1` — "Java 앱 서버" (Ubuntu 24.04 + JRE 25) |
| `base/web/Dockerfile` | 베이스 `grindaday-base-web:1` — "웹 서버" (Ubuntu 24.04 + nginx) |
| `app/api/Dockerfile` | 앱 `grindaday-api:<버전>` — jar만 COPY. 여러 대로 띄울 수 있음 |
| `app/web/Dockerfile`, `app/web/nginx.conf` | 앱 `grindaday-web:<버전>` — 웹 파일 + nginx 설정 (`/` → 파일, `/api` → api 컨테이너들로 분산) |
| `test.sh` | API와 Web 테스트. 개발하는 곳에서 돌립니다 (JDK 25, Node, Docker 필요) |
| `build/api/Dockerfile`, `build/web/Dockerfile` | 빌드용 컨테이너 — 소스를 받아 `app.jar`와 `dist/`만 내보냅니다. 실행되는 이미지가 아닙니다 |
| `build.sh` | API(`../Grind-A-Day-API`)와 Web(`../Grind-A-Day-Web`) 빌드 → `artifacts/` → 이미지. 테스트는 하지 않습니다 (Docker만 필요) |
| `docker-compose.yml` | 운영 구성: `web` + `api` + `db` |
| `backup.sh`, `restore.sh` | DB 백업(`pg_dump` → `backups/`), 복원 테스트(`--test`), 복원 |

```bash
bash test.sh                          # 개발하는 곳에서. 통과한 커밋만 main 에 올리기

# 여기부터 배포하는 곳에서
cp .env.example .env                  # DB_PASSWORD 채우기
bash build.sh
docker compose up -d                  # http://localhost
docker compose up -d --scale api=3    # API 3대 → 이후 docker compose restart web

./backup.sh                           # DB 백업 → backups/grindaday-<날짜>.dump
./restore.sh --test backups/<파일>    # 임시 컨테이너에 복원해 보기 (운영 DB 는 그대로)
./restore.sh backups/<파일>           # 운영 DB 를 그 시점으로 되돌리기
```

운영 구조 그림과 운용 명령 모음: [docs/deploy-architecture.pdf](docs/deploy-architecture.pdf) (원본 `docs/deploy-architecture.html`)

설계 이유는 API 저장소 `Grind-A-Day-API/docs/deploy/deployment.md`, 백업은 `Grind-A-Day-API/docs/db/backup.md`에 있습니다.
