# 기능: 답안 제출·채점

[← DB 문서](../README.md) · 상태: ⬜ 계획 — 2단계 `POST /api/attempts` (채점), 3단계 `attempts` 테이블 (기록 저장)

지금은 브라우저가 `answer_key`를 받아 직접 채점합니다. 정답이 응답에 그대로 보이므로, 서버가 채점하고 결과만 돌려주도록 바꾸는 기능입니다.

## 관계도

`attempts`, `study_sessions`는 아직 없습니다 (3단계에서 생성, 컬럼은 "예정").

![답안 제출·채점 관계도](../diagrams/submit-attempt.svg)

| 테이블 | 이 기능에서 하는 일 |
|---|---|
| [t_questions](../tables/t_questions.md) | `answer_key`로 채점, `prompt.time_limit_ms`로 느린 정답 판정 |
| [t_explanations](../tables/t_explanations.md) | 채점 결과와 함께 돌려줄 해설 |
| `attempts` (예정, [사용자 테이블](../tables/planned-user-tables.md)) | 답안 1건 = 1행 기록 |

## 채점 규칙 (지금 웹 `grader.ts` 기준)

| `answer_type` | 결과 |
|---|---|
| `choice` | 맞으면 `correct`(1점), 틀리면 `wrong`(0점) |
| `exact_text` | 대소문자 무시 일치 → `correct`. 오타 `allow_typo`글자 이내(4글자 이상 단어만) → `near_miss`(0.5점). 그 외 `wrong` |
| `ungraded` | `ungraded` (점수 없음) |

맞혔더라도 응답 시간이 `time_limit_ms`(8초)를 넘으면 `slow_correct`입니다.

## 바뀔 흐름

1. 클라이언트가 `POST /api/attempts`로 `question_id`, 답, 응답 시간을 보냅니다.
2. 서버가 `t_questions`에서 `answer_type`·`answer_key`를 읽어 채점합니다.
3. 결과(`outcome`, `score`, 정답)와 해설을 돌려줍니다.
4. 조회 API(`GET /api/questions`) 응답에서 `answer_key`를 뺍니다.
5. (3단계) 결과를 `attempts`에 저장하고, [복습 스케줄](review-schedule.md)이 이 결과로 단계를 옮깁니다.
