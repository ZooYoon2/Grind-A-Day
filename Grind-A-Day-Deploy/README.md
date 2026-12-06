# Grind-A-Day-Deploy

Grind-A-Day의 웹과 API를 Docker 이미지로 묶어 배포하는 저장소입니다. 구성은 WEB(nginx) – WAS(Spring Boot) – DB(PostgreSQL) 3계층입니다.

| 폴더/파일 | 역할 |
|---|---|
| `base/api/Dockerfile` | 베이스 `grindaday-base-api:1` — "Java 앱 서버" (Ubuntu 24.04 + JRE 25) |
| `base/web/Dockerfile` | 베이스 `grindaday-base-web:1` — "웹 서버" (Ubuntu 24.04 + nginx) |
| `app/api/Dockerfile` | 앱 `grindaday-api:<버전>` — jar만 COPY. 여러 대로 띄울 수 있음 |
| `app/web/Dockerfile`, `app/web/nginx.conf` | 앱 `grindaday-web:<버전>` — 웹 파일 + nginx 설정 (`/` → 파일, `/api` → api 컨테이너들로 분산) |
| `build.sh` | API(`../Grind-A-Day-API`)와 Web(`../Grind-A-Day-Web`) 빌드 → `artifacts/` → 이미지 |
| `docker-compose.yml` | 운영 구성: `web` + `api` + `db` |

```bash
cp .env.example .env                  # DB_PASSWORD 채우기
bash build.sh
docker compose up -d                  # http://localhost
docker compose up -d --scale api=3    # API 3대 → 이후 docker compose restart web
```

운영 구조 그림과 운용 명령 모음: [docs/deploy-architecture.pdf](docs/deploy-architecture.pdf) (원본 `docs/deploy-architecture.html`)

설계 이유는 API 저장소 `Grind-A-Day-API/docs/deployment.md`에 있습니다.
