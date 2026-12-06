# 02. 초기 데이터를 앱 코드에서 Flyway 마이그레이션으로

## 무엇을 만들었나

- 콘텐츠 초기 데이터(단어 900 · 문제 8,100 · 해설 6,300 …)를 넣는 방식을 바꿨습니다. 이전에는 앱의 `ContentSeeder`가 JSON 을 읽어 넣었고, 이제는 Flyway 가 `V2__seed_content.sql`을 실행합니다.
- 바뀐 파일
  - `content/build-data.mjs` — JSON 8개 대신 SQL 파일 1개를 생성. 이미 있는 V2 를 바꾸려 하면 멈춤
  - `src/main/resources/db/migration/V2__seed_content.sql` — 생성 결과 (새 파일)
  - `content/ContentSeeder.kt`, `src/main/resources/seed/` — 삭제
  - `content/ContentController.kt` — `/api/meta`가 파일을 읽지 않음
  - `src/test/.../content/ContentMigrationTest.kt` — 새 테스트
- 결정 기록: [decisions.md D-004, D-005](../design/decisions.md#d-004-콘텐츠-초기-데이터를-flyway-마이그레이션으로) / 전체 흐름: [content-pipeline.md](../db/content-pipeline.md)

## 요청이 처리되는 흐름

이번 변경은 **요청 처리 흐름은 그대로**이고, 그 앞의 **기동 순서**가 바뀌었습니다.

```
[이전]  JVM 시작 → DataSource(DB 연결) → Flyway: V1 → Hibernate validate → 빈 생성
        → ContentSeeder.afterSingletonsInstantiated(): items 가 0개면 JSON 8개 읽어 persist
        → Tomcat 열림 → 요청 받음

[지금]  JVM 시작 → DataSource → Flyway: V1, V2 (DB 잠금 안에서, 적용 안 된 것만)
        → Hibernate validate → 빈 생성 → Tomcat 열림 → 요청 받음
```

`GET /api/items` 하나의 흐름은 그대로입니다: DispatcherServlet → `ContentController.items()` → `ItemRepository.findAll(Sort.by("id"))` → `SELECT * FROM items ORDER BY id` → 엔티티 → `ItemDto` → Jackson(snake_case, `@JsonRawValue`) → JSON.

## 새로 쓴 개념 / 어노테이션

| 이름 | 역할 | 없으면 어떻게 되나 |
|---|---|---|
| Flyway 버전 마이그레이션 (`V2__…`) | 번호 순서대로 한 번만 실행되는 SQL | 데이터를 넣는 코드를 앱이 직접 가져야 함 |
| `flyway_schema_history` | 적용한 버전·체크섬 기록 | 어떤 DB 에 무엇이 들어갔는지 알 수 없음 |
| 체크섬 검증 | 적용된 파일이 바뀌면 기동을 막음 | 환경마다 데이터가 몰래 달라질 수 있음 |
| advisory lock | Flyway 가 마이그레이션 동안 잡는 DB 잠금 | api 여러 대가 같은 INSERT 를 동시에 실행 → 기본키 충돌 |
| `INSERT … ON CONFLICT DO NOTHING` | 같은 기본키 행이 있으면 건너뜀 | 예전 방식으로 데이터가 있던 DB 에서 V2 가 실패 |
| `'…'::jsonb` | 문자열 리터럴을 jsonb 로 변환 | jsonb 컬럼은 암묵 변환도 되지만, 명시하면 의도가 보이고 잘못된 JSON 은 바로 에러 |
| `jsonPath(...)` (MockMvc) | 응답 JSON 안쪽 값 검사 | 응답 전체 문자열을 비교해야 함 |

## 설계 선택과 이유

- **V2(한 번만) vs R__(바뀔 때마다):** "처음에 기본값을 넣고 이후엔 운영 중에 관리"가 목표라 V2 를 골랐습니다. R__는 원본을 고칠 때마다 덮어쓰므로 운영 중의 수정과 충돌합니다.
- **Flyway vs DB 이미지 init 스크립트:** init 스크립트는 운영 DB 컨테이너에만 들어갑니다. 개발 DB 와 테스트(Testcontainers)에는 따로 넣어야 합니다. Flyway 는 jar 안에 있으므로 api 가 붙는 모든 DB 에 같은 순서로 적용됩니다.
- **생성기를 결정적으로:** `meta.json`의 `generated_at` 같은 값을 SQL 에 넣으면 생성기를 돌릴 때마다 파일이 바뀌고, 그러면 체크섬이 깨집니다. 그래서 그 값을 없앴습니다(D-005).
- **생성기의 덮어쓰기 보호:** 적용된 V2 를 다시 생성해 덮어쓰는 실수가 가장 흔할 것이라 생성기가 직접 막습니다. 의도한 경우만 `--force`.
- **배치 INSERT 설정 삭제:** `reWriteBatchedInserts`, `hibernate.jdbc.batch_size`, `order_inserts`는 시더의 대량 INSERT 를 빠르게 하려던 설정이라 함께 지웠습니다. 나중에 대량 쓰기가 생기면 그때 다시 검토합니다.

## Kotlin 포인트

- 생성자 파라미터에서 `mapper: ObjectMapper`(앞에 `val` 없음)는 생성자에서만 쓰고 프로퍼티로 남지 않는 값이었습니다. 이 값이 필요 없어지면서 파라미터째 지웠습니다. Spring 은 남은 생성자 파라미터만 보고 주입합니다.
- 테스트 이름의 백틱(`` `V2 마이그레이션으로 …` ``)은 Kotlin 에서 공백이 들어간 함수 이름을 허용하는 문법입니다. 테스트 리포트에 문장 그대로 나옵니다.

## 테스트

```bash
./gradlew test        # Docker 필요. 빈 PostgreSQL 컨테이너에 V1·V2 적용 후 검사
```

- `ContentMigrationTest`: `/api/meta` 개수(900 / 8,100 / 6,300 / 30), `generated_at`이 없는지, `/api/items/1`의 jsonb 필드가 객체로 나오는지
- 수동 검증(이번 작업에서 한 것)
  1. 변경 전 코드로 개발 DB 를 띄워 "V1 + 시더 데이터" 상태를 만들고, 새 코드를 띄움 → V2 가 충돌 없이 적용됨 (`ON CONFLICT DO NOTHING` 확인)
  2. 빈 DB 에 새 코드로 V1·V2 적용 → API 응답 7종을 예전 `seed/*.json`과 깊게 비교 → 모두 같음

## 실수 / 막혔던 점

- 웹 설정 화면이 `meta.generated_at`을 화면에 쓰고 있었습니다. 처음에는 "아무도 안 쓴다"고 생각했습니다. 응답 필드를 지울 때는 클라이언트 코드에서 **필드 이름으로** 검색해야 합니다.
- 새 API 와 옛 웹을 같이 띄우면 설정 화면에서 `generated_at.slice`가 에러를 냅니다. 둘을 함께 배포합니다.

## 더 공부할 것

- Flyway 문서: Migrations(versioned / repeatable), `validate`, `repair`, `baseline`
- 운영 DB 가 생긴 뒤 "단어 추가분만" V3 로 뽑는 생성기 기능
- Spring Boot Actuator health — 헬스체크 전용 주소, DB 상태 포함 여부(`management.endpoint.health.show-details`)
