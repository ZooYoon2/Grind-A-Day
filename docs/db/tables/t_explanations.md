# t_explanations — 문제 해설

[← DB 문서](../README.md) · 6,300행 · 쓰는 기능: [문제 풀기](../features/solve-question.md), [답안 제출·채점](../features/submit-attempt.md)

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | `question.id`와 같은 값 | `11` |
| `question_id` | bigint | X | FK → [`t_questions.id`](t_questions.md) | 해설이 붙는 문제 | `11` |
| `type` | varchar(255) | X | | 해설 종류. 지금은 `summary`뿐 | `summary` |
| `body` | text | X | | 해설 본문 | `go (verb) = 가다. 과거형은 went ...` |

예전의 `target`(모두 NULL)과 `reveal_when`(모두 `after_attempt`)은 쓰이지 않아 지웠습니다. API 응답에는 `target: null`, `reveal_when: "after_attempt"`가 고정값으로 나가고, `type`은 예전 이름 `kind`로 나갑니다 ([이름 대응표](../README.md#db-이름과-api-이름)).

## 키·인덱스

- **인덱스:** `idx_explanations_question_id (question_id)` — 문제별 해설 조회용
- 문제 하나에 해설이 여러 개 붙을 수 있는 1:N 구조입니다(오답 보기별 해설 등). 지금은 문제당 1개입니다.

## 행 수가 6,300 인 이유

채점하지 않는 말하기 2종(`speak_read`, `speak_sentence`)은 해설이 없어서 단어당 7개, 900 × 7 = 6,300행입니다.

## 확인

```sql
SELECT body FROM t_explanations WHERE question_id = 11;
```
