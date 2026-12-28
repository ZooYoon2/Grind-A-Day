# 03. 학습 기록을 브라우저에서 DB 로

## 무엇을 만들었나

- 브라우저 `localStorage`에만 있던 진도, 답안, 세션, 설정을 사용자별로 DB 에 저장합니다. 명세: [study-records.md](../api/study-records.md)
- 테이블 5개(`V3__user_tables.sql`), 첫 Service(`study/StudyRecordService.kt`), 공통 에러 응답(`common/ApiExceptionHandler.kt`)
- 로그인은 아직 없습니다. "지금 사용자"를 정하는 곳을 `user/CurrentUser.kt` 하나로 모았습니다.

## 요청이 처리되는 흐름

답 하나를 골랐을 때 (`POST /api/attempts`):

```
브라우저: 채점 → 화면에 바로 결과 표시 → 요청을 outbox 에 넣음 → 순서대로 전송
  → CORS 검사 → DispatcherServlet
  → Jackson: JSON → SaveAttemptsRequest (snake_case → camelCase)      실패하면 400 INVALID_JSON
  → @Valid: 범위 검사                                                  실패하면 400 INVALID_INPUT
  → CurrentUserConfig: @CurrentUserId 자리에 사용자 번호를 채움
  → StudyRecordController.saveAttempts → StudyRecordService.saveAttempts
       BEGIN
       SELECT 이미 있는 답안 id  →  없는 것만 INSERT t_attempts
       SELECT 그 단어의 진도      →  있으면 UPDATE, 없으면 INSERT t_user_progress
       COMMIT                                                          제약에 걸리면 ROLLBACK, 409 CONFLICT
  → 204 No Content
```

## 새로 쓴 개념 / 어노테이션

| 이름 | 역할 | 없으면 어떻게 되나 |
|---|---|---|
| `@Service` | 비즈니스 규칙이 있는 계층 | 컨트롤러에 HTTP 와 저장 규칙이 섞임 |
| `@Transactional` | 메서드 전체를 한 트랜잭션으로 | 답안은 저장되고 진도는 안 바뀐 상태가 남을 수 있음 |
| 변경 감지 (dirty checking) | 트랜잭션 안에서 읽은 엔티티의 값을 바꾸면 끝날 때 UPDATE | 직접 UPDATE 를 써야 함 |
| `em.persist` 와 `save` | persist 는 바로 INSERT, `save`는 id 가 이미 있으면 SELECT 를 먼저 함 | id 를 직접 정하는 엔티티 1,000개면 SELECT 1,000번 |
| `@Modifying @Query("delete …")` | DELETE 한 문장으로 지움 | `deleteByUserId`는 전부 읽고 하나씩 지움 |
| `@RestControllerAdvice` | 예외 → 에러 JSON 을 한곳에서 | 컨트롤러마다 try-catch |
| `@Valid`, `@field:Min` | 요청 값 검사 | 잘못된 값이 DB 제약까지 가서 이유를 알기 어려움 |
| `HandlerMethodArgumentResolver` | 컨트롤러 파라미터를 채우는 규칙을 직접 만듦 | 메서드마다 "지금 사용자"를 구하는 코드 |
| 복합 외래키 | 두 컬럼 조합이 맞아야 저장 | 남의 세션에 답안을 붙이는 실수를 DB 가 못 막음 |

## 설계 선택과 이유

- **id 를 브라우저가 만든다 (멱등):** 서버가 저장했는데 응답만 끊기면 브라우저는 실패로 보고 다시 보냅니다. 서버가 id 를 붙이면 같은 답안이 두 줄 생깁니다. uuid 를 미리 붙여 보내면 "이미 있는 id"로 알아볼 수 있습니다.
- **답안과 진도를 한 요청으로:** 두 요청으로 나누면 하나만 성공할 수 있습니다. 한 트랜잭션이면 둘 다 되거나 둘 다 안 됩니다.
- **화면은 기다리지 않고 저장은 뒤에서:** 답마다 응답을 기다리면 느린 연결에서 멈칫합니다. 못 보낸 요청은 브라우저에 적어 두었다가 다시 보냅니다.
- **사용자 번호를 요청으로 받지 않는다:** `?user_id=2`를 받으면 번호만 바꿔 남의 기록을 볼 수 있습니다. 이런 취약점을 IDOR 라고 합니다.

## Kotlin 포인트

- `@field:Min(0)`: 생성자 프로퍼티는 파라미터, 필드, getter 를 한 번에 만들어서 어노테이션이 붙을 곳을 적어 줍니다.
- 목록 안의 객체까지 검사하려면 `List<@Valid ProgressDto>`처럼 타입 자리에 붙입니다. `-Xemit-jvm-type-annotations` 컴파일 옵션이 있어야 바이트코드에 남습니다 (`build.gradle.kts`에 있음).
- `@Transactional`은 클래스를 상속한 프록시로 동작합니다. Kotlin 클래스는 기본이 `final`이라 `plugin.spring`이 대신 `open`으로 바꿔 줍니다.
- `@IdClass`는 `equals`/`hashCode`가 필요해서 data class 로 만들고, 엔티티는 data class 로 만들지 않습니다.

## 테스트

```bash
./gradlew test --tests '*StudyRecordTest'
```

저장 후 다시 읽기, 두 번 보내기, 하나만 실패할 때 모두 취소되는지, 늦게 온 옛 진도, 다른 사용자의 기록이 보이거나 바뀌지 않는지를 진짜 PostgreSQL 로 봅니다.

## 실수 / 막혔던 점

- **`crypto.randomUUID()`가 없었습니다.** https 나 localhost 에서만 쓸 수 있는 함수라, 집 안 주소(http)로 열면 `undefined`입니다. `getRandomValues`로 직접 만들었습니다.
- **조회는 되는데 저장만 403 이었습니다.** 브라우저는 같은 출처라도 PUT·POST·DELETE 에는 `Origin`을 붙입니다. nginx 뒤의 Spring 은 자기 주소를 `http://…:80`으로 알고 있어서, `:8000`이나 https 로 열면 다른 출처로 보고 막았습니다. nginx 가 `X-Forwarded-Proto`와 `X-Forwarded-Port`를 넘기게 해서 풀었습니다.

## 더 공부할 것

- 로그인: OAuth 2.0 / OpenID Connect, 세션과 JWT 의 차이, CSRF
- 동시에 같은 행을 고칠 때: `@Version`(낙관적 잠금), `SELECT … FOR UPDATE`(비관적 잠금)
