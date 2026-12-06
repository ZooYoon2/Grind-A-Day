# 사용자 테이블 (계획 — 3단계, 미구현)

[← DB 문서](../README.md) · 쓰는 기능: [답안 제출·채점](../features/submit-attempt.md), [복습 스케줄](../features/review-schedule.md)

지금 사용자 데이터는 브라우저 `localStorage`에 있습니다. 3단계에서 서버 DB 로 옮길 때 아래 모양으로 만들 계획이며, 컬럼은 구현하면서 확정합니다.
**테이블을 실제로 만들면 이 파일에서 빼고 `tables/<테이블>.md`로 하나씩 옮깁니다.** 만들 때 [이름 규칙](../README.md#이름-규칙)에 따라 `t_` 접두어를 붙입니다 (`t_users`, `t_user_progress` …).

```
users ──< user_progress   (단어별 단계, 다음 복습일)
      ──< attempts        (답안 1건 = 1행, 채점 결과)
      ──< study_sessions  (하루 학습 세션)
      ──  user_settings   (1:1)
```

| 테이블 | 핵심 컬럼 (예정) | 가리킬 테이블 |
|---|---|---|
| `user_progress` | `user_id`, `vocab_entry_id`, `policy_id`, `status`, `due_date`, `state`(JSON: stage, card_state, review_count, lapse_count …) | users, [t_vocab_entries](t_vocab_entries.md), [t_study_policies](t_study_policies.md) |
| `attempts` | `user_id`, `question_id`, `session_id`, `outcome`, `score`, `response`(JSON), `grade_detail`(JSON), `response_ms`, `created_at` | users, [t_questions](t_questions.md), study_sessions |
| `study_sessions` | `user_id`, `study_date`, `started_at`, `ended_at`, `new_count`, `review_count` | users |
| `user_settings` | `timezone`, `day_start_hour`, `daily_new_limit`, `review_cap`, `backlog_stop`, `leech_threshold` … | users |

`users` 테이블(로그인)은 4단계 인증에서 만듭니다. 그 전까지 사용자를 어떻게 구분할지는 3단계 설계 때 정합니다.
