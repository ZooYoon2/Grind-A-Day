# 용어집

이 프로젝트 문서와 코드 주석에 나오는 용어를 모았습니다. 각 용어에 "이 프로젝트에서는 어디에 있나"를 같이 적습니다.
새 용어가 문서에 처음 나오면 여기에 추가합니다.

## 구성과 실행

| 용어 | 뜻 | 이 프로젝트에서는 |
|---|---|---|
| 저장소 (repository) | Git 으로 버전 관리하는 폴더 하나 | `Grind-A-Day-API`, `-Web`, `-Deploy` 세 개. 상위 `Grind-A-Day/`는 저장소가 아닌 작업 공간 |
| API 서버 | 화면 없이 HTTP 요청에 JSON 으로 답하는 서버 | 이 저장소. `/api/**`만 제공 |
| 클라이언트 | API 를 부르는 쪽 | 웹(`Grind-A-Day-Web`), 나중에 안드로이드 앱 |
| API 명세 | URL·메서드·요청/응답 모양에 대한 약속 | [api/](../api/README.md). 서버와 클라이언트가 공유하는 유일한 것 |
| WEB / WAS / DB | 3계층 구성. WEB = 정적 파일과 요청 전달(nginx), WAS = 앱 로직(Spring Boot), DB = 데이터 저장 | 배포 compose 의 `web`, `api`, `db` 서비스 |
| 이미지 (image) | 컨테이너를 만드는 틀. 실행에 필요한 파일을 묶은 것 | `grindaday-api`(JRE + jar), `grindaday-web`(nginx + dist) |
| 빌드용 컨테이너 | 결과물(jar, dist)을 만들 때만 쓰고 버리는 컨테이너. 실행용 이미지에는 결과물만 옮긴다 | `Grind-A-Day-Deploy/build/{api,web}/Dockerfile` |
| 빌드 컨텍스트 | `docker build`가 Docker 에 넘기는 폴더. `.dockerignore`로 막은 파일은 넘어가지 않는다 | `build/api/Dockerfile.dockerignore`는 전부 막고 소스만 연다 |
| Docker 소켓 | Docker 엔진에 명령을 보내는 통로. 컨테이너에 넘기면 그 컨테이너가 호스트의 모든 컨테이너와 파일을 다룰 수 있다 | 빌드용 컨테이너에는 넘기지 않는다 |
| 컨테이너 (container) | 이미지로 띄운 실행 단위 하나 | `api-1`, `api-2`, `db-1` … |
| Docker Compose | 컨테이너 여러 개를 yml 파일 하나로 정의하고 한 번에 띄우는 도구 | 개발용 `Grind-A-Day-API/docker-compose.yml`(DB만), 운영용 `Grind-A-Day-Deploy/docker-compose.yml`(web·api·db) |
| 볼륨 (volume) | 컨테이너를 지워도 남는 저장 공간 | `pgdata` — PostgreSQL 데이터. `docker compose down -v`의 `-v`가 이것까지 지운다 |
| 포트 공개 (ports) | 컨테이너 포트를 호스트(내 PC) 포트에 연결 | 개발 DB `127.0.0.1:5432`, 운영은 web 의 `80`만 공개 |
| **헬스체크 (healthcheck)** | 주기적으로 "살아 있니?"를 물어보는 명령. 성공하면 `healthy`, 연속으로 실패하면 `unhealthy` | 운영 compose 의 api 는 15초마다 컨테이너 안에서 `curl http://localhost:8080/api/health`를 실행한다. `/api/health`는 파일도 DB 도 보지 않고 바로 `{"status":"UP"}`을 주는 주소라, 200 이 나오면 "이 컨테이너의 앱이 살아서 요청을 받는다"는 뜻(`common/HealthController.kt`). web 은 api 가 healthy 가 된 뒤에 뜬다(`depends_on: condition: service_healthy`). `docker compose ps`의 STATUS 에 보인다 |
| start_period | 헬스체크에서 기동 직후 실패를 세지 않는 유예 시간 | api 는 90초. 첫 기동 때 Flyway 가 테이블과 데이터를 넣는 동안 |
| 로드밸런서 | 요청을 여러 서버에 나눠 보내는 것 | nginx 의 `upstream api`. api 를 `--scale api=3`으로 늘리면 돌아가며 보냄 |
| 수동 / 능동 헬스체크 | 수동 = 실제 요청이 실패하는 것을 보고 판단. 능동 = 먼저 주기적으로 찔러 봄 | nginx(무료)는 수동(`max_fails`)만. Docker 헬스체크는 능동 |
| 환경 변수 | 프로그램 밖에서 넣어 주는 설정 값 | `DB_HOST`, `PORT`, `APP_CORS_ALLOWED_ORIGINS` … `application.properties`의 `${이름:기본값}` |

## 데이터와 DB

| 용어 | 뜻 | 이 프로젝트에서는 |
|---|---|---|
| 콘텐츠 | 모든 사용자에게 같은, 읽기 전용 학습 자료 | 단어·문제·해설·Part 묶음·SRS 정책 (7개 테이블) |
| 사용자 데이터 | 사용자마다 다르고 계속 바뀌는 데이터 | 학습 진도·답안 기록·설정 (`t_user_progress`, `t_attempts` …) |
| 원본 / 생성기 | 사람이 고치는 파일 / 그것을 다른 형식으로 바꾸는 스크립트 | `content/vocab_raw.json` / `content/build-data.mjs` ([content-pipeline.md](../db/content-pipeline.md)) |
| 시드 (seed), 초기 데이터 | 빈 DB 에 처음 넣는 기본 데이터 | `V2__seed_content.sql`. 예전에는 `seed/*.json` + `ContentSeeder` |
| 결정적 (deterministic) | 같은 입력이면 항상 같은 출력 | 생성기는 원본이 같으면 같은 SQL 을 만든다. 체크섬이 바뀌지 않게 하려는 것 |
| 마이그레이션 (migration) | DB 구조나 데이터를 바꾸는 작업을 순서 있는 파일로 남긴 것 | `src/main/resources/db/migration/V*.sql` |
| Flyway | 마이그레이션 파일을 순서대로 한 번씩 실행해 주는 도구. Spring Boot 가 기동 시 자동 실행 | V1 = 콘텐츠 테이블, V2 = 콘텐츠 데이터, V3 = 사용자 테이블, V4 = Day → Part 이름 변경 |
| 버전 마이그레이션 `V<n>__<설명>.sql` | 한 번만 실행되는 마이그레이션. 번호 순서대로 실행 | `V1__schema.sql`, `V2__seed_content.sql` |
| 반복 마이그레이션 `R__<설명>.sql` | 파일 내용이 바뀔 때마다 다시 실행되는 마이그레이션 | 쓰지 않음 ([content-pipeline.md](../db/content-pipeline.md#왜-반복-마이그레이션r__을-쓰지-않았나)) |
| `flyway_schema_history` | Flyway 가 "어떤 파일을 언제 적용했나"를 적는 테이블 | psql 에서 `select * from flyway_schema_history;` |
| 체크섬 (checksum) | 파일 내용으로 계산한 짧은 값. 한 글자만 바뀌어도 달라짐 | 적용된 V 파일이 바뀌면 Flyway 가 기동을 막는 근거 |
| 플레이스홀더 (placeholder) | SQL 안의 `${이름}`을 설정 값으로 바꿔 넣는 Flyway 기능 | 콘텐츠에 `${`가 있으면 오작동하므로 생성기가 막는다 |
| DB 잠금 (advisory lock) | 여러 접속 중 하나만 어떤 작업을 하도록 PostgreSQL 이 주는 잠금 | Flyway 가 사용. api 여러 대가 동시에 떠도 마이그레이션은 한 번만 |
| 트랜잭션 | 여러 SQL 을 "전부 성공 아니면 전부 취소"로 묶는 것 | V2 는 한 트랜잭션. 중간에 실패하면 아무 행도 남지 않음 |
| 기본키 (PK) / 외래키 (FK) | 행을 구별하는 값 / 다른 테이블의 기본키를 가리키는 값 | `t_vocab_entries.id` / `t_question_vocab_entries.vocab_entry_id → t_vocab_entries.id` |
| `ON CONFLICT DO NOTHING` | INSERT 할 때 같은 기본키가 이미 있으면 그 행만 건너뜀 (PostgreSQL) | 예전 V2 의 INSERT (D-008 리셋 때 뺌) |
| jsonb | PostgreSQL 의 JSON 컬럼 타입. 저장할 때 검사·변환해 둠 | `prompt`, `answer_key`, `params`, `topics` ([db/README.md](../db/README.md#json-컬럼을-쓰는-이유)) |
| PostgreSQL | 이 프로젝트의 DB (버전 17) | 개발은 이 저장소 compose, 운영은 Deploy compose 의 `db` |
| psql | PostgreSQL 명령줄 클라이언트 | `docker compose exec db psql -U grindaday` |

## 백업

| 용어 | 뜻 | 이 프로젝트에서는 |
|---|---|---|
| 백업 / 복원 | 어느 시점의 데이터를 따로 보관 / 그것으로 DB 를 되돌림 | Deploy 저장소 `backup.sh`, `restore.sh` ([backup.md](../db/backup.md)) |
| 3-2-1 규칙 | 사본 3개(원본 포함), 매체 2종류, 1개는 다른 장소. 확장판 3-2-1-1-0 은 오프라인/불변 사본 1개 + 복원 검증 오류 0 | 볼륨(원본) + `backups/` + `BACKUP_COPY_DIR`(설정 필요) |
| 오프사이트 (offsite) | 원본과 다른 장소. 화재·도난·서버 해킹에 같이 당하지 않는 곳 | `BACKUP_COPY_DIR` (클라우드 동기화 폴더, 다른 디스크) |
| RPO / RTO | 사고 때 잃어도 되는 데이터의 양(시간) / 서비스를 되살리는 데 걸려도 되는 시간 | 지금 RPO 최대 24시간 (하루 1번 백업) |
| 논리 백업 | DB 내용을 SQL 이나 그와 같은 형태로 뽑는 백업 | `pg_dump -Fc` → `grindaday-<날짜>.dump` |
| 물리 백업 | 데이터 파일 자체를 복사하는 백업 | 쓰지 않음 (`pg_basebackup`, 공부 노트 `Grind-A-Day/docs/db-backup-pitr.md`) |
| `pg_dump` / `pg_restore` | PostgreSQL 논리 백업 도구 / custom 포맷 백업을 복원하는 도구 | db 컨테이너 안의 것을 `docker compose exec`로 실행 |
| 복원 테스트 | 백업을 실제로 복원해 보고 데이터가 맞는지 확인 | `./restore.sh --test <파일>` (임시 컨테이너) |
| WAL | Write-Ahead Log. 데이터 파일을 바꾸기 전에 변경 내용을 먼저 적는 로그. 장애 복구와 PITR 의 기반 | PostgreSQL 내부 `pg_wal/` |
| PITR (시점 복구) | 베이스 백업 + WAL 재생으로 원하는 시각의 상태로 복구 | 미적용 (공부 노트 `Grind-A-Day/docs/db-backup-pitr.md`) |
| 복제 (replication) | 다른 서버에 데이터를 실시간으로 복사. **가용성**용이지 백업이 아님 (실수도 복사됨) | 쓰지 않음 |

## Spring 과 서버 코드

| 용어 | 뜻 | 이 프로젝트에서는 |
|---|---|---|
| Spring Boot | 설정을 자동으로 해 주는 Spring 기반 서버 프레임워크 | 4.1, Kotlin |
| 빈 (bean) | Spring 이 만들어 관리하는 객체. 필요한 곳에 자동으로 넣어 줌(의존성 주입) | `ContentController`, Repository 들 |
| DispatcherServlet | 들어온 HTTP 요청을 URL 에 맞는 컨트롤러 메서드로 보내는 Spring 의 입구 | [architecture.md](architecture.md) 요청 흐름 ① |
| Controller | HTTP 요청을 받아 응답을 돌려주는 계층 (`@RestController`) | `content/ContentController.kt` |
| Service | 비즈니스 로직 계층 (`@Service`) | `study/StudyRecordService.kt` |
| 멱등 (idempotent) | 같은 요청을 여러 번 해도 한 번 한 것과 결과가 같음 | 학습 기록 저장 API. 응답이 끊기면 그대로 다시 보낼 수 있다 |
| 변경 감지 (dirty checking) | 트랜잭션 안에서 읽은 엔티티를 바꾸면 끝날 때 Hibernate 가 UPDATE 를 보냄 | `StudyRecordService.upsertProgress` |
| outbox (보낼 편지함) | 보낼 요청을 먼저 적어 두고 순서대로 보내며, 실패하면 다시 보내는 방식 | 웹 `src/engine/outbox.ts` |
| UUID | 겹칠 걱정 없이 어디서나 만들 수 있는 128비트 id | `t_study_sessions.id`, `t_attempts.id` |
| Repository | DB 읽기·쓰기 계층. 인터페이스만 쓰면 Spring Data JPA 가 구현을 만들어 줌 | `content/ContentRepositories.kt` |
| Entity | DB 테이블 한 행에 대응하는 클래스 (`@Entity`) | `content/ContentEntities.kt` |
| DTO | API 요청·응답 모양 전용 클래스. 엔티티를 그대로 내보내지 않기 위해 씀 | `ItemDto`, `MetaDto` … (`ContentController.kt` 위쪽) |
| JPA / Hibernate | 객체 ↔ 테이블 변환 표준(JPA)과 그 구현체(Hibernate) | 엔티티 조회에 사용 |
| `ddl-auto=validate` | 기동 시 엔티티와 실제 테이블 모양이 맞는지 검사만 함. 다르면 기동 실패 | 테이블은 Flyway 만 만든다 |
| Jackson | Kotlin 객체 ↔ JSON 변환 라이브러리 | 응답 필드를 snake_case 로 (`spring.jackson.property-naming-strategy`) |
| `@JsonRawValue` | 문자열 필드를 따옴표로 감싸지 않고 JSON 그대로 내보냄 | jsonb 컬럼(String)을 객체로 응답 |
| snake_case / camelCase | `answer_type` / `answerType` 이름 짓는 방식 | JSON 은 snake_case, Kotlin 은 camelCase |
| CORS | 브라우저가 다른 출처(origin)의 API 호출을 막는 규칙과, 서버가 허용을 알리는 방법 | `common/CorsConfig.kt` ([노트 01](../study-notes/01-cors-client-separation.md)) |
| jar | 컴파일된 서버를 묶은 실행 파일. `java -jar`로 실행 | `./gradlew build` → `build/libs/`. 마이그레이션 SQL 도 안에 들어감 |
| classpath | 실행 중인 프로그램이 파일을 찾는 경로. `src/main/resources/`가 여기에 들어감 | Flyway 기본 위치 `classpath:db/migration` |

## 테스트

| 용어 | 뜻 | 이 프로젝트에서는 |
|---|---|---|
| Testcontainers | 테스트 중에 Docker 로 진짜 DB 컨테이너를 띄우고 끝나면 지우는 라이브러리 | `TestcontainersConfiguration.kt`. Docker 가 꺼져 있으면 테스트가 skipped |
| `@SpringBootTest` | 앱 전체를 띄워서 하는 통합 테스트 | 모든 테스트 클래스 |
| MockMvc | 실제 포트 없이 DispatcherServlet 에 가짜 요청을 넣어 보는 도구 | `CorsConfigTest`, `ContentMigrationTest` |
| jsonPath | 응답 JSON 안의 값을 `$.counts.items` 같은 경로로 꺼내 비교 | `ContentMigrationTest` |

## 학습 도메인

| 용어 | 뜻 | 테이블 / 필드 |
|---|---|---|
| vocab entry (단어장 항목) | 학습할 영어 표제어 하나. `vocab` = vocabulary(어휘). API 에서는 예전 이름 item | `t_vocab_entries` |
| lemma (표제어) | 사전에 올리는 대표형. 동사는 원형, 명사는 단수 (went → go) | `t_vocab_entries.lemma` (API `title`) |
| question | 단어장 항목을 묻는 문제 하나. 단어당 9개 | `t_questions` |
| 문제 형태 (type) | 문제 형태 9종 (`mc_en_ko`, `cloze_fresh` …) | `t_questions.type` (API `format`, [content-pipeline.md](../db/content-pipeline.md#문제-형태-9종)) |
| answer_type | 채점 방식: `choice` 보기 선택, `exact_text` 직접 입력, `ungraded` 채점 안 함(말하기) | `t_questions.answer_type` |
| collection / Part | 단어 30개 묶음. 날짜와 상관없음 | `t_collections` (`type = part`) |
| SRS (간격 반복) | 맞히면 복습 간격을 늘리고 틀리면 줄이는 학습법 | `t_study_policies.params.stages` |
| stage | SRS 단계 0~6. 단계마다 간격과 시험 형태가 정해져 있음 | `stages[].interval`, `stages[].tests` |
| near_miss | 오타 1글자 정도로 거의 맞힌 답 | 웹 `grader.ts` |
| leech | 계속 틀리는 단어 | `params.leech_threshold` |
