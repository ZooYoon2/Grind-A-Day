# 백엔드 학습 노트

백엔드 기능을 하나 구현할 때마다 노트를 한 개씩 남깁니다.
"코드가 무엇을 하는가"보다 **"왜 이렇게 했는가, 다른 선택지는 무엇이었나"**를 적는 것이 목적입니다.
포트폴리오로 볼 때도 이 노트가 설계 역량을 보여 주는 근거가 됩니다.

## 파일 이름 규칙

```
NN-주제.md        예) 01-seed-data-loading.md, 02-entity-json-column.md
```

## 목록

| # | 주제 | 로드맵 단계 | 핵심 키워드 |
|---|---|---|---|
| 00 | (예시) Hello API | 0 | `@RestController`, `@GetMapping`, DispatcherServlet |
| 01 | [프론트·백엔드 서버 분리와 CORS](01-cors-client-separation.md) | 0 | Same-Origin Policy, preflight, `WebMvcConfigurer`, `@ConfigurationProperties`, MockMvc |
| 02 | [초기 데이터를 앱 코드에서 Flyway 마이그레이션으로](02-seed-to-flyway-migration.md) | 1, 5 | Flyway versioned/repeatable, 체크섬, advisory lock, `ON CONFLICT`, 결정적 생성기 |
| 03 | [학습 기록을 브라우저에서 DB 로](03-study-records-to-db.md) | 3 | `@Service`, `@Transactional`, 멱등, 변경 감지, `@Valid`, `@RestControllerAdvice`, 복합 외래키 |
| 04 | [운영 중인 컬럼 이름 바꾸기](04-rename-column-in-production.md) | 1 | `RENAME COLUMN`, 트랜잭션 DDL, `ddl-auto=validate`, 확장 → 이동 → 축소 |

## 노트 템플릿

```markdown
# NN. 주제

## 무엇을 만들었나
- 기능 한 줄 요약, 관련 API / 파일 링크

## 요청이 처리되는 흐름
- 요청 → 컨트롤러 → 서비스 → 리포지토리 → DB → 응답 순서로, 각 단계에서 일어나는 일

## 새로 쓴 개념 / 어노테이션
| 이름 | 역할 | 없으면 어떻게 되나 |
|---|---|---|

## 설계 선택과 이유
- 선택지 A vs B, 고른 이유, 버린 쪽의 단점

## Kotlin 포인트
- Java와 다르게 동작하는 부분 (data class, null 안전성, allOpen 플러그인 등)

## 테스트
- 무엇을 어떻게 검증했나, 실행 명령

## 실수 / 막혔던 점

## 더 공부할 것
- 공식 문서 링크, 다음에 확인할 질문
```
