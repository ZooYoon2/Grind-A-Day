# 시작하기

## 사전 준비

| 도구 | 버전 | 필요한 경우 |
|---|---|---|
| JDK | 25 | 백엔드 (Gradle toolchain이 맞춰 주지만 로컬에 있으면 빠름) |
| Node.js | 20+ | 웹 프론트를 띄우거나, 단어 데이터를 다시 변환할 때만 |
| Docker Desktop | 최신 (WSL2 백엔드) | **필수.** 개발용 PostgreSQL 실행, 테스트(Testcontainers), API 이미지 빌드 |

Gradle은 설치하지 않아도 됩니다. 이 저장소에 있는 Wrapper(`gradlew`)가 정해진 버전(9.9.2)을 내려받아 씁니다.

## 저장소 구성

API와 웹은 **서로 다른 Git 저장소**입니다. 로컬에서는 한 폴더 아래에 나란히 둡니다.

```
Grind-A-Day/                 # 작업 공간 (Git 아님)
├── Grind-A-Day-API/         # 이 저장소 — Spring Boot API + content/ + docs/  (IntelliJ로 연다)
└── Grind-A-Day-Web/         # 웹 클라이언트 저장소 — React + Vite            (VS Code로 연다)
```

아래 명령은 각 저장소 루트에서 실행합니다.

## 실행 — 백엔드와 프론트는 따로 뜬다

| 무엇 | 위치 | 명령 | 주소 |
|---|---|---|---|
| 백엔드 API | `Grind-A-Day-API/` | `./gradlew bootRun` (Windows: `gradlew.bat bootRun`) | http://localhost:8080/api/... |
| 웹 프론트 (개발) | `Grind-A-Day-Web/` | `npm install && npm run dev` | http://localhost:5173 |
| 웹 프론트 (배포 빌드 미리보기) | `Grind-A-Day-Web/` | `VITE_API_BASE_URL=http://localhost:8080 npm run build && npm run preview` | http://localhost:4173 |

```bash
# 터미널 1 — 백엔드 (Grind-A-Day-API/)
docker compose up -d                          # PostgreSQL 17 을 localhost:5432 에 띄움 (처음 한 번, PC 재부팅 후 다시)
./gradlew bootRun                             # 첫 기동: Flyway 가 V1(테이블) → V2(콘텐츠 데이터) 실행. 이후 기동은 건너뜀
curl -i http://localhost:8080/api/meta        # 프론트 없이 API만 확인

# 터미널 2 — 프론트 (Grind-A-Day-Web/, 0.0.0.0 으로 열림. API 는 페이지를 연 호스트의 :8080 으로 부름)
npm run dev
```

- 백엔드는 프론트가 없어도 혼자 뜨고 테스트됩니다. 프론트도 백엔드 주소만 바꾸면 어느 서버에든 붙습니다.
- 백엔드 포트를 바꾸려면 `PORT=9090 ./gradlew bootRun`. 그러면 프론트 `.env.development`의 주소도 같이 바꿉니다.
- 프론트 포트를 바꾸면 백엔드 CORS 허용 목록(`app.cors.allowed-origins`)에도 추가해야 합니다. 안 그러면 브라우저 콘솔에 CORS 에러가 납니다.

## DB 확인 (PostgreSQL)

| 하고 싶은 것 | 명령 |
|---|---|
| SQL 콘솔 열기 | `docker compose exec db psql -U grindaday` |
| 테이블 목록 / 구조 | psql 안에서 `\dt` / `\d t_vocab_entries` |
| 마이그레이션 기록 | `select version, description, success from flyway_schema_history;` |
| jsonb 안쪽 조회 | `select id, prompt->>'stem' from t_questions limit 5;` |
| DB 완전 초기화 | `docker compose down -v` 후 `docker compose up -d` (볼륨 삭제 → 다음 기동 때 처음부터) |

IntelliJ Ultimate의 Database 창으로도 붙을 수 있습니다: `localhost:5432`, DB·계정·비밀번호 모두 `grindaday`(개발용 기본값).

DB 접속 정보는 환경 변수 `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`로 바꿉니다 (`application.properties`).

## 다른 기기에서 접속 (Tailscale·같은 공유기)

- 백엔드(Spring Boot)와 프론트(`vite.config.ts`의 `host: true`) 모두 `0.0.0.0`으로 열린다.
- 프론트는 `VITE_API_BASE_URL`이 비어 있으면 **페이지를 연 호스트의 `:8080`**으로 API를 부른다 (`Grind-A-Day-Web/src/engine/data.ts`).
  `0.0.0.0`은 "모든 네트워크에서 받겠다"는 **서버 쪽 주소**라 요청 목적지로는 못 쓴다.
- 새 출처(예: `http://100.x.x.x:5173`)는 CORS 허용 목록에 있어야 한다. 이 PC 전용 주소는 커밋하지 않는
  `config/application.properties`(실행 위치의 `./config/`, Spring Boot가 자동으로 읽고 기본 설정보다 우선)에 둔다.
  ```properties
  app.cors.allowed-origins=http://localhost:5173,http://localhost:4173,http://<Tailscale IP>:5173,http://<기기이름>.<tailnet>.ts.net:5173
  ```
- Windows 방화벽: 처음 실행할 때 java / node 허용 창에서 "허용". MagicDNS 이름(`*.ts.net`)은 `allowedHosts`로 허용해 둠.

## 배포

**웹 + API를 Docker 이미지 하나로 묶어 배포하는 방법은 [deployment.md](deploy/deployment.md)에 있습니다** (`Grind-A-Day-Deploy` 저장소).
아래는 각각 따로 배포할 때의 방법입니다.

### 백엔드 jar 단독 실행

PostgreSQL 접속 정보를 환경 변수로 줍니다.
```bash
./gradlew bootJar                           # build/libs/GrindADay-0.0.1-SNAPSHOT.jar
DB_HOST=<DB 주소> DB_PASSWORD=<비밀번호> \
APP_CORS_ALLOWED_ORIGINS=https://<프론트 도메인> \
java -jar build/libs/GrindADay-0.0.1-SNAPSHOT.jar
```

### 웹 프론트
```bash
# Grind-A-Day-Web/
VITE_API_BASE_URL=https://<백엔드 도메인> npm run build    # 없으면 빌드가 실패하도록 막아 둠
# dist/ 폴더를 정적 호스팅(GitHub Pages, Netlify, Nginx 등)에 올림
```

> PowerShell에서는 `$env:VITE_API_BASE_URL="https://<백엔드 도메인>"; npm run build` 처럼 씁니다. (`VAR=값 명령` 형식은 bash 문법)

`VITE_API_BASE_URL`은 **빌드할 때** JS 파일 안에 문자열로 박힙니다. 백엔드 주소가 바뀌면 프론트를 다시 빌드해야 합니다.

## 테스트

```bash
./gradlew test                     # Grind-A-Day-API/ — 백엔드. Docker 로 PostgreSQL 컨테이너를 띄워서 검사 (Docker 가 꺼져 있으면 전부 skipped)
npm test                           # Grind-A-Day-Web/ — 프론트 엔진(채점·스케줄) 테스트
```

## 단어 데이터 수정

원본 → SQL → DB 흐름과 상황별 방법은 [content-pipeline.md](db/content-pipeline.md)에 있습니다. 아직 운영 DB 가 없는 지금은 이렇게 합니다.

```bash
# content/vocab_raw.json 수정 후, Grind-A-Day-API/ 에서
node content/build-data.mjs --force                 # 검증 통과 시 db/migration/V2__seed_content.sql 재생성
docker compose down -v && docker compose up -d      # 개발 DB 를 비운다 (V2 가 이미 적용된 DB 는 체크섬이 달라 기동이 막히므로)
./gradlew bootRun                                   # Flyway 가 V1 → 새 V2 를 적용
```

> `--force` 없이 실행하면, V2 내용이 바뀔 때 생성기가 멈추고 이유를 알려 줍니다. 운영 DB 에 V2 가 적용된 뒤에는 V2 를 고치지 말고 새 마이그레이션(V3…)을 추가합니다.
>
> 학습을 시작한 뒤에는 단어를 중간에 넣거나 지우지 말고 **맨 뒤에 추가**하세요. id가 원본 순서로 매겨지기 때문에, 순서가 바뀌면 기존 기록이 다른 단어를 가리키게 됩니다.
>
> SRS 정책(`POLICY`)을 바꿨다면 웹 저장소의 `Grind-A-Day-Web/scripts/fixtures/study_policies.json`에도 복사해 두세요 (프론트 테스트용 사본).
