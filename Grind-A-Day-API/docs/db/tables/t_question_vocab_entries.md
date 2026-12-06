# t_question_vocab_entries — 문제 ↔ 단어장 항목 (연결 테이블)

[← DB 문서](../README.md) · 8,100행 · 쓰는 기능: [문제 풀기](../features/solve-question.md)

API 에서는 예전 이름 그대로 `/api/question-items`, `item_id`로 나갑니다 ([이름 대응표](../README.md#db-이름과-api-이름)).

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `question_id` | bigint | X | PK, FK → [`t_questions.id`](t_questions.md) | | `11` |
| `vocab_entry_id` | bigint | X | PK, FK → [`t_vocab_entries.id`](t_vocab_entries.md) | | `1` |

예전의 `role` 컬럼(문제에서 단어의 역할)은 8,100행 모두 `tests`라 지웠습니다. API 응답에는 `role: "tests"`가 고정값으로 나갑니다.

## 키·인덱스

- **기본키:** (`question_id`, `vocab_entry_id`) 복합키 — 같은 문제-단어 쌍이 두 번 들어갈 수 없음
- **인덱스:** `idx_question_vocab_entries_vocab_entry_id (vocab_entry_id)` — 복합키 인덱스는 앞 컬럼(`question_id`)으로 찾을 때만 쓰이므로, "이 단어의 문제"를 찾으려고 따로 둡니다.

## 왜 연결 테이블인가

문제 하나가 단어 여러 개를 묻는 형태(예: 두 단어 구별하기)를 나중에 넣을 수 있게 N:M 으로 열어 둔 것입니다. 지금 데이터는 문제 1개 = 단어 1개입니다.

## 확인

```sql
SELECT q.id, q.type FROM t_question_vocab_entries qv JOIN t_questions q ON q.id = qv.question_id
 WHERE qv.vocab_entry_id = 1 ORDER BY q.id;     -- 단어 1번의 문제 9개
```
