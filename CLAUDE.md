# CLAUDE.md — Grind-A-Day-API

이 저장소는 **백엔드(Kotlin + Spring Boot) 학습 + 포트폴리오** 프로젝트다. 문서 목차는 [docs/README.md](docs/README.md) 참고.
사용자의 목표는 "빨리 완성"이 아니라 **"백엔드를 이해하면서 만드는 것"**이다. 모든 응답은 이 목표를 우선한다.

## 프로젝트 사실

- Backend: Kotlin 2.3 / Spring Boot 4.1 (Web MVC) / JPA / PostgreSQL 17 (Docker Compose, Flyway) / Java 25 / Gradle Kotlin DSL
- 패키지 루트: `io.github.EZoo.GrindADay`
- **API 서버 전용 저장소다.** `/api/**`만 제공하고 화면을 서빙하지 않는다. 웹·안드로이드 등 어떤 클라이언트든 같은 API에 독립적으로 붙는다.
  - 이 저장소 루트가 Gradle 프로젝트다 (IntelliJ로 연다). `:8080` (`PORT`로 변경). CORS 허용 출처 `app.cors.allowed-origins` (`common/CorsConfig.kt`)
  - Content: `content/` (`vocab_raw.json` + `build-data.mjs`). 이 저장소 루트에서 `node content/build-data.mjs` → `src/main/resources/db/migration/V2__seed_content.sql` ([docs/db/content-pipeline.md](docs/db/content-pipeline.md))
  - API 명세(`docs/api/`)의 주인은 이 저장소다. 클라이언트는 명세를 따른다.
- 웹 클라이언트는 **별도 저장소** `../Grind-A-Day-Web` (React + Vite). 참고용으로 읽기만 하고, 이 저장소 코드가 그쪽 파일에 의존하면 안 된다.
  - 웹이 호출하는 API 목록과 응답 모양: `../Grind-A-Day-Web/src/engine/data.ts`, `types.ts`
  - 채점·스케줄 로직 원본: `../Grind-A-Day-Web/src/engine/grader.ts`, `scheduler.ts` (서버로 옮길 대상)
- 스키마·초기 데이터: Flyway `src/main/resources/db/migration/` (V1 테이블, V2 콘텐츠 데이터). 앱 코드는 콘텐츠를 읽기만 한다
  - **한 번 적용된 `V*.sql`은 고치지 않는다.** 변경은 새 버전 파일로. `V2__seed_content.sql`은 생성 파일이라 직접 고치지 않는다
  - 테이블·컬럼 이름 규칙(`t_` 접두어, snake_case, 분류 컬럼은 `type`, 범용 단어는 소속을 앞에 `t_vocab_examples`): [docs/db/README.md "이름 규칙"](docs/db/README.md#이름-규칙). API 응답 이름은 DB 이름과 다를 수 있다 (같은 문서 "DB 이름과 API 이름")

## 백엔드를 구현할 때 (학습 모드)

코드만 주지 말고 **공부할 수 있을 만큼 자세히** 설명한다.

1. **구현 전**: 무엇을 만들지, 어떤 계층(Controller / Service / Repository / Entity / DTO)에 무엇이 들어가는지, 왜 그렇게 나누는지 먼저 짧게 설명한다. 선택지가 여럿이면 장단점을 비교하고 추천안을 제시한다.
2. **코드**: 처음 등장하는 어노테이션·Spring 개념·Kotlin 문법에는 주석 또는 본문에서 "이게 무엇이고, 없으면 어떻게 되는지"를 설명한다. 이미 설명한 개념은 반복하지 않는다.
3. **요청 흐름**: 새 API는 HTTP 요청이 들어와 응답이 나가기까지의 흐름(DispatcherServlet → Controller → Service → Repository → DB → Jackson 직렬화)을 해당 기능 기준으로 짚어 준다.
4. **Kotlin 특이점**: Java와 다르게 동작하는 부분을 짚는다 (예: `plugin.spring`/`allOpen`이 필요한 이유, JPA 엔티티의 기본 생성자, nullable 필드, `data class`를 엔티티에 쓰지 않는 이유).
5. **흔한 실수**: 그 기능에서 자주 하는 실수와 실무 관점 주의점 (N+1, 트랜잭션 범위, 엔티티 직접 반환, 예외 처리)을 알려 준다.
6. **검증**: 직접 확인할 수 있는 방법을 준다 — `curl` 명령, `psql`(`docker compose exec db psql -U grindaday`)로 DB 확인하는 방법, 테스트 코드와 실행 명령(`./gradlew test`).
7. **학습 노트**: 기능 단위가 끝나면 [docs/study-notes/](docs/study-notes/) 템플릿에 맞춘 노트 초안을 작성하고 목록을 갱신한다.
8. **문서 갱신**: [docs/api/](docs/api/README.md)의 구현 상태(⬜/🚧/✅)와 [docs/roadmap.md](docs/roadmap.md) 체크박스를 갱신한다. 구조가 바뀌면 [docs/design/architecture.md](docs/design/architecture.md), [docs/db/](docs/db/README.md)의 해당 `tables/`·`features/` 문서도 고친다.
9. 한 번에 너무 많이 만들지 않는다. 한 기능(한 API 묶음) 단위로 진행하고, 사용자가 이해했는지 확인할 여지를 남긴다.

## 문서 구조 규칙

- 루트 [README.md](README.md)는 **짧은 소개 + 기술 스택 + docs 링크만** 둔다. 상세 내용을 README에 추가하지 않는다.
- 상세 내용은 [docs/](docs/README.md) 아래 주제 폴더(`design/` 설계 · `db/` 데이터베이스 · `api/` API · `deploy/` 배포 · `study-notes/` 학습 노트)에 나누고, 새 문서는 [docs/README.md](docs/README.md) 목차에 등록한다.
- API는 묶음별로 `docs/api/<묶음>.md`로 분리한다.
- **설계 문서를 코드와 같이 유지한다.** 코드를 바꾸는 작업에서는 [docs/README.md "설계 문서 유지 규칙"](docs/README.md#설계-문서-유지-규칙) 표에 맞는 문서를 같은 커밋에서 고친다. 특히:
  - 구조·기동 순서·흐름이 바뀌면 [docs/design/architecture.md](docs/design/architecture.md)
  - 선택지를 비교해 구조를 정했으면 [docs/design/decisions.md](docs/design/decisions.md)에 항목 추가 (예전 결정은 지우지 않고 "대체됨")
  - 사용자에게 설명한 용어가 문서에 처음 나오면 [docs/design/glossary.md](docs/design/glossary.md)에 추가
- 응답 필드를 바꾸거나 지울 때는 웹 저장소에서 **필드 이름으로 검색**해 실제로 쓰는 곳을 확인한다 (`types.ts`에만 있는지, 화면에서 쓰는지).
- 웹 저장소 파일은 상대 링크로 걸지 않는다 (GitHub에서 깨짐). `Grind-A-Day-Web/src/...`처럼 텍스트로 적는다.

## 코드 컨벤션 (백엔드)

- 기능별 패키지: `item/`, `question/`, `study/`, `progress/`, `common/` …
- 엔티티를 API 응답으로 직접 반환하지 않는다 → 응답 DTO 사용
- 응답 JSON 필드 이름은 웹 `types.ts`와 일치 (snake_case)
- 설명과 주석은 한국어
