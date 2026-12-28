# t_study_sessions — 학습 세션

[← DB 문서](../README.md) · "학습 시작" 1번 = 1행 · 쓰는 기능: [답안 제출·채점](../features/submit-attempt.md)

| 컬럼 | 타입 | NULL | 키 | 설명 |
|---|---|---|---|---|
| `id` | uuid | X | PK | **클라이언트가 만듭니다** ([D-012](../../design/decisions.md)) |
| `user_id` | bigint | X | FK → [t_users](t_users.md) | |
| `study_date` | date | X | | 학습일 (새벽 4시 전은 전날) |
| `started_at` | timestamptz | X | | |
| `ended_at` | timestamptz | O | | 창을 그냥 닫으면 NULL 로 남음 |
| `new_count`, `review_count` | integer | X | | 이 세션에서 마친 새 단어 / 복습 단어 수 |

- `uq_study_sessions_id_user_id` UNIQUE (`id`, `user_id`): `id`만으로 이미 유일하지만, [t_attempts](t_attempts.md)의 복합 외래키가 가리키려면 이 조합에 UNIQUE 가 있어야 합니다.
- `idx_study_sessions_user_id_started_at`: 한 사용자의 세션을 시간순으로 읽을 때 씁니다.
