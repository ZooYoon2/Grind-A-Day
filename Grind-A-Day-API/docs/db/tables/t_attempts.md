# t_attempts — 푼 답안

[← DB 문서](../README.md) · 답 1번 = 1행, 고치지 않고 쌓기만 함 · 쓰는 기능: [답안 제출·채점](../features/submit-attempt.md)

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | uuid | X | PK | 클라이언트가 만듦. 같은 id 를 다시 보내면 무시 ([D-012](../../design/decisions.md)) | |
| `user_id` | bigint | X | FK → [t_users](t_users.md) | | `1` |
| `question_id` | bigint | X | FK → [t_questions](t_questions.md) | | `11` |
| `session_id` | uuid | O | FK① → [t_study_sessions](t_study_sessions.md) | 옛 백업에 세션이 없으면 NULL | |
| `outcome` | varchar(255) | X | CHECK | `correct` / `slow_correct` / `near_miss` / `wrong` / `ungraded` | `correct` |
| `score` | double precision | O | | 1 / 0.5 / 0. 채점하지 않는 문제는 NULL | `1` |
| `response` | jsonb | X | | 낸 답. 문제 형태마다 다름 | `{"choice": "D"}` |
| `response_ms` | integer | X | | 답하는 데 걸린 시간 | `3200` |
| `stage_before`, `stage_after` | integer | X / O | | 답하기 전 단계 / 이 답으로 판정이 끝났을 때의 새 단계 | `0`, `1` |
| `is_retry` | boolean | X | | 틀린 뒤 다시 푼 것 | `false` |
| `target_word_hit` | boolean | O | | 말하기 문제에서 목표 단어가 들렸나 | |
| `study_date` | date | X | | 학습일 | `2026-12-28` |
| `created_at` | timestamptz | X | | 답한 시각 | |

- **복합 외래키 ①** `fk_attempts_session` (`session_id`, `user_id`): 세션의 주인과 답안의 주인이 같아야 합니다. 앱 코드가 확인을 빠뜨려도 남의 세션에 답안을 붙일 수 없습니다.
- `idx_attempts_user_id_created_at`: 한 사용자의 답안을 시간순으로 읽을 때, `idx_attempts_session_id`: 세션을 지울 때 가리키는 답안이 있는지 찾을 때 씁니다.
- API 에서는 `stage_before` ~ `study_date`를 `grade_detail` 객체로 묶습니다.
