# 기능: 문제 풀기 (문제·해설 보여 주기)

[← DB 문서](../README.md) · 상태: ✅ 1단계 (조회 API). 채점은 지금 브라우저에서 함 → 서버 채점은 [답안 제출·채점](submit-attempt.md)

"단어 `go`를 `spell_hint` 형태로 물어라" 하면 그 문제를 찾아 보여 주고, 답한 뒤 해설을 보여 주는 기능입니다.

## 관계도

![문제 풀기 관계도](../diagrams/solve-question.svg)

| 테이블 | 이 기능에서 하는 일 |
|---|---|
| [t_vocab_entries](../tables/t_vocab_entries.md) | 어떤 단어의 문제인가 |
| [t_vocab_examples](../tables/t_vocab_examples.md) | 학습 화면에 보여 줄 예문. 빈칸 문제의 문장은 생성 때 이미 `prompt`에 복사돼 있어 채점에는 쓰지 않음 |
| [t_question_vocab_entries](../tables/t_question_vocab_entries.md) | 단어 → 문제 찾기 |
| [t_questions](../tables/t_questions.md) | 문제 형태, 화면에 보일 `prompt`, 채점용 `answer_key` |
| [t_explanations](../tables/t_explanations.md) | 답한 뒤 보여 줄 해설 |

## 데이터 흐름

1. 웹이 `GET /api/items`, `/api/questions`, `/api/question-items`, `/api/explanations`를 받습니다.
2. 브라우저가 `/api/question-items` 응답(DB `t_question_vocab_entries`)으로 "(단어 id, 형태) → 문제"표를 만들어 둡니다 (`Grind-A-Day-Web/src/engine/data.ts`의 `byItemFormat`).
3. 어떤 형태를 낼지는 복습 단계가 정합니다 ([복습 스케줄](review-schedule.md)의 `stages[].tests`).
4. 답하면 브라우저가 `answer_key`로 채점하고(`grader.ts`), 해설을 보여 줍니다.

> `question.id = item.id × 10 + 형태 번호`라서 연결 테이블 없이도 계산으로 찾을 수 있지만, id 규칙에 기대지 않으려고 연결 테이블로 찾습니다.

## 같은 결과를 SQL 로

```sql
SELECT q.id, q.prompt, e.body
  FROM t_question_vocab_entries qv
  JOIN t_questions q         ON q.id = qv.question_id
  LEFT JOIN t_explanations e ON e.question_id = q.id     -- 말하기 문제는 해설이 없어서 LEFT JOIN
 WHERE qv.vocab_entry_id = 1 AND q.type = 'spell_hint';
```
