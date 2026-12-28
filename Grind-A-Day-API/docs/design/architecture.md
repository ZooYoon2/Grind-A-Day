# 아키텍처

이 프로젝트가 어떤 조각으로 되어 있고 어떻게 동작하는지 설명하는 중심 문서입니다.
용어는 [glossary.md](glossary.md), 콘텐츠 데이터 흐름은 [content-pipeline.md](../db/content-pipeline.md), "왜 이렇게 했나"는 [decisions.md](decisions.md)에 있습니다.

## 전체 구조 — 클라이언트와 API 서버의 완전 분리

```
┌─ 웹 (Grind-A-Day-Web) ──┐   ┌─ 안드로이드 앱 (예정) ─┐   ┌─ curl / Postman ─┐
│ Vite 정적 사이트         │   │                        │   │                   │
│ 개발 :5173 / 미리보기 :4173│   │                        │   │                   │
│ fetch(API_BASE + '/api/…')│   │  HTTP 클라이언트        │   │                   │
└────────────┬─────────────┘   └───────────┬────────────┘   └─────────┬─────────┘
             │ 브라우저 → CORS 검사 대상     │ 브라우저 아님 → CORS 무관   │
             └──────────────┬──────────────┴──────────────┬─────────────┘
                            ▼  HTTP (REST, JSON)           ▼
┌──────────────────────── Spring Boot API 서버 (:8080) ─────────────────────┐
│  ⓪ CORS 필터       ── 허용된 프론트 출처인지 확인 (CorsConfig)             │
│  ① DispatcherServlet ── URL에 맞는 컨트롤러를 찾음                          │
│  ② @RestController  ── 요청 파라미터/바디 받기, 응답 DTO                   │
│  ③ @Service         ── 비즈니스 로직 (채점, 스케줄링)                      │
│  ④ Repository (JPA) ── DB 읽기/쓰기                                       │
│  ⑤ PostgreSQL 17  ── Docker 컨테이너. 스키마는 Flyway (db/migration)       │
│                                                                           │
│  화면(HTML)은 서빙하지 않는다. /api/** 만 있다.                              │
└───────────────────────────────────────────────────────────────────────────┘
```

- **백엔드는 API 서버만 한다.** 화면이 무엇이든(웹, 안드로이드, 다른 클라이언트) 같은 API를 쓴다.
- **프론트엔드는 별도 정적 사이트다.** 자기 포트로 뜨고, 자기 방식으로 배포한다. 백엔드 주소는 환경 변수 `VITE_API_BASE_URL`로 받는다.
- 둘은 **URL + HTTP 메서드 + JSON 모양**(= API 명세, [api/](../api/README.md))만 공유한다. 서로의 빌드 도구·코드를 모른다.
- 개발 중에는 웹 프론트와 API의 출처(origin)가 다르므로 **CORS 설정이 필요**하다 → [frontend-guide.md](../api/frontend-guide.md#4-두-서버가-연결되는-방식-cors)
- 배포 이미지(`Grind-A-Day-Deploy`)에서는 nginx가 웹 파일과 `/api`를 같은 출처로 묶으므로 CORS가 필요 없다 → [deployment.md](../deploy/deployment.md)

| 구성 요소 | 개발 | 배포 | 빌드 도구 |
|---|---|---|---|
| 백엔드 API | `./gradlew bootRun` → `:8080` | jar 실행 (`PORT`, `APP_CORS_ALLOWED_ORIGINS` 환경 변수) | Gradle |
| 웹 프론트 | `npm run dev` → `:5173` | `npm run build` → `dist/`를 정적 호스팅에 업로드 | npm / Vite |
| 콘텐츠 변환 | `node content/build-data.mjs` (콘텐츠를 고칠 때만) | — (결과 `V2__seed_content.sql`이 jar 에 포함됨) | Node 내장만 |
| DB | `docker compose up -d` (이 저장소) → `:5432` | Deploy 저장소 compose의 `db` 컨테이너 | Docker |
| 배포 이미지 | — | `Grind-A-Day-Deploy/build.sh` (빌드용 컨테이너) → `grindaday-web`(nginx) + `grindaday-api`(Spring, 여러 대 가능) ([deployment.md](../deploy/deployment.md)) | Docker |

## 계층별 역할

| 계층 | 하는 일 | 하지 않는 일 |
|---|---|---|
| Controller | HTTP ↔ Kotlin 객체 변환, 입력 검증(`@Valid`), 상태 코드 결정 | 비즈니스 규칙 판단, DB 직접 접근 |
| Service | 비즈니스 로직, 트랜잭션 경계(`@Transactional`) | HTTP 개념(요청, 헤더)을 아는 것 |
| Repository | 엔티티 저장·조회 (Spring Data JPA) | 로직 |
| Entity | DB 테이블과 1:1 매핑되는 객체 | API 응답으로 직접 나가는 것 (→ DTO 사용) |
| DTO | API 요청·응답 모양 (프론트 `types.ts`와 일치) | DB 매핑 |
| Config | 횡단 설정 (CORS 등) — `common/` | 기능 로직 |
| 마이그레이션 (Flyway) | 테이블 생성·변경, 콘텐츠 초기 데이터 — `db/migration/V*.sql` | 앱 실행 중의 읽기·쓰기 |

## 서버가 뜰 때 일어나는 일

`./gradlew bootRun`이나 컨테이너 시작으로 api 가 뜰 때의 순서입니다. 요청을 받기 **전에** DB 가 준비됩니다.

```
① JVM 시작, application.properties + 환경 변수 읽기
② DataSource — PostgreSQL 에 연결 (DB_HOST, DB_PORT …). 실패하면 여기서 종료
③ Flyway — DB 잠금을 잡고 flyway_schema_history 확인
            적용 안 된 V*.sql 만 번호 순서대로 실행    빈 DB: V1 콘텐츠 테이블 → V2 콘텐츠 데이터 → V3 사용자 테이블 → V4 Day → Part 이름 변경
            적용된 파일의 체크섬이 다르면 종료         (자세히: content-pipeline.md)
④ Hibernate — 엔티티와 테이블 모양 비교 (ddl-auto=validate). 다르면 종료
⑤ 빈 생성 — Controller, Repository, CorsConfig …
⑥ Tomcat 이 :8080 을 열고 요청을 받기 시작
⑦ (운영 compose) Docker 헬스체크가 /api/health 200 을 확인 → healthy → web(nginx) 시작
```

- ③에서 잠금을 잡으므로 api 가 여러 대 동시에 떠도 마이그레이션은 한 번만 실행됩니다.
- 앱 코드는 콘텐츠 테이블을 읽기만 합니다. 쓰는 것은 사용자 테이블(`t_user…`, `t_study_sessions`, `t_attempts`)뿐입니다.
- 기동이 실패하면 첫 에러 로그가 ②·③·④ 중 어디인지 보면 원인이 좁혀집니다.

## 저장소와 폴더 구조

API와 클라이언트는 **Git 저장소부터 분리**한다. 로컬에서는 작업 공간 폴더 하나에 나란히 둔다.

```
Grind-A-Day/                      # 작업 공간 (Git 아님). AI 작업은 여기서, 세부 작업은 각 저장소에서
├── Grind-A-Day-API/              # ── 저장소 ① 백엔드 API (Kotlin + Spring Boot). IntelliJ로 연다 ← 이 저장소
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradlew / gradlew.bat     #    Gradle Wrapper
│   ├── src/main/kotlin/io/github/EZoo/GrindADay/
│   │   ├── GrindADayApplication.kt   # 진입점 (@SpringBootApplication)
│   │   ├── common/CorsConfig.kt      # CORS 허용 출처 (app.cors.allowed-origins)
│   │   ├── common/HealthController.kt # GET /api/health — 헬스체크 전용, DB 안 거침
│   │   ├── common/ApiExceptionHandler.kt # 예외 → 에러 JSON
│   │   ├── content/                  # 학습 콘텐츠 조회 (1단계): Entities, Repositories, Controller(+DTO)
│   │   ├── user/                     # 사용자, "지금 요청한 사용자"를 정하는 곳 (CurrentUser.kt)
│   │   └── study/                    # 학습 기록 저장 (3단계): Entities, Repositories, Dtos, Service, Controller
│   ├── src/main/resources/
│   │   ├── application.properties    # 서버 설정 (포트, DB, JPA, CORS)
│   │   └── db/migration/             # Flyway 마이그레이션 (테이블·초기 데이터는 여기서만 만든다)
│   │       ├── V1__schema.sql            # 콘텐츠 테이블 8개 (직접 작성)
│   │       ├── V3__user_tables.sql       # 사용자 테이블 5개 (직접 작성)
│   │       ├── V4__rename_day_to_part.sql # 단어 묶음 이름 Day → Part (직접 작성)
│   │       └── V2__seed_content.sql      # 콘텐츠 초기 데이터 (content/ 생성기가 만듦, 직접 고치지 않음)
│   ├── src/test/kotlin/...           # 테스트 (Testcontainers 로 진짜 PostgreSQL)
│   ├── docker-compose.yml        #    개발용 PostgreSQL
│   ├── content/                  #    콘텐츠 원본(vocab_raw.json)과 생성기(build-data.mjs) → V2__seed_content.sql
│   └── docs/                     #    설계·API 명세·학습 문서 (모든 클라이언트가 보는 기준)
│
├── Grind-A-Day-Deploy/           # ── 저장소 ③ 배포 이미지. base/{api,web} + build/{api,web} + app/{api,web}, test.sh, build.sh, 운영 compose (web·api·db)
│
└── Grind-A-Day-Web/              # ── 저장소 ② 웹 클라이언트 (AI 생성, React + Vite). VS Code로 연다
    ├── package.json, vite.config.ts
    ├── .env.development          #    개발용 API 주소 (http://localhost:8080)
    ├── scripts/selftest.ts       #    엔진 테스트 (+ fixtures/study_policies.json)
    └── src/engine/
        ├── data.ts               #    ★ 백엔드 API 호출 지점
        ├── types.ts              #    ★ API 응답 JSON 모양 (백엔드 DTO의 기준)
        ├── grader.ts, scheduler.ts   # 채점·SRS → 서버로 옮길 대상
        ├── storage.ts            #    학습 기록: 서버에서 받아 메모리에 두고, 바뀌면 저장 요청
        └── outbox.ts             #    저장 요청을 순서대로 보내고, 끊기면 다시 보냄
```

### 왜 이렇게 나누는가

| 저장소 | 누구 것인가 | 다른 쪽에 의존하는가 |
|---|---|---|
| `Grind-A-Day-API` | 백엔드 (포트폴리오 본체) | 없음. 생성된 `V2__seed_content.sql`이 git에 있어 Node 없이도 빌드·기동 가능 |
| `Grind-A-Day-Web` | 웹 클라이언트 | 백엔드 **주소**와 **API 명세**만 앎. API 저장소 파일을 읽지 않음 |

- 실행·배포 단위가 다르면 저장소도 나눈다. 각 저장소는 자기 일정대로 빌드·배포·버전 관리를 한다.
- **API 명세(`docs/api/`)와 콘텐츠(`content/`)는 API 저장소가 가진다.** 데이터와 계약의 주인은 서버이고, 클라이언트는 그것을 따른다.
- 저장소가 나뉘었으므로 API를 바꿀 때는 **API 저장소에서 명세를 먼저 갱신 → 클라이언트 저장소에서 반영** 순서로 커밋한다.
- 프론트 테스트가 쓰는 SRS 정책은 웹 저장소 `scripts/fixtures/`에 사본을 둔다. (정책을 바꾸면 사본도 갱신)

| 방식 | 구조 | 특징 |
|---|---|---|
| 한 서버가 화면+API (이전) | `static/`에 프론트 빌드 결과를 넣음 | 같은 출처라 CORS 불필요. 클라이언트가 웹 하나일 때 간단 |
| 모노레포 | 저장소 하나에 `backend/`, `frontend/` 폴더 | API·클라이언트를 커밋 하나로 묶기 쉬움. 혼자·소규모에 흔함 |
| **현재: 저장소 분리** | `Grind-A-Day-API` / `Grind-A-Day-Web` | 배포·버전 관리가 독립. 클라이언트가 늘어도 같은 API. CORS 필요 |

### 클라이언트가 늘어날 때

안드로이드 앱은 `Grind-A-Day-Android` 저장소(Android Studio로 여는 독립 Gradle 프로젝트)로 같은 작업 공간에 추가한다. 앱은 API 명세(`docs/api/`)만 공유하고, 빌드 설정(Android Gradle Plugin)과 배포 주기(스토어 심사)가 서버와 다르다.

## 로직이 지금 어디에 있고, 어디로 가는가

| 로직 | 현재 위치 | 최종 위치 | 단계 |
|---|---|---|---|
| 콘텐츠 데이터 | DB (Flyway V2 로 적재) + 조회 API (`content/`) | — | 1 |
| 채점 | 브라우저 `grader.ts` | 서버 Service | 2 |
| SRS 스케줄 | 브라우저 `scheduler.ts` | 서버 Service | 3 |
| 학습 기록 | DB (`study/`) | — | 3 |

채점과 스케줄이 서버로 가야 하는 이유도 같다. 안드로이드 앱이 붙으면 같은 로직을 Kotlin으로 또 짜야 하는데, 서버에 있으면 모든 클라이언트가 같은 결과를 받는다.

자세한 계획은 [roadmap.md](../roadmap.md)를 참고하세요.
