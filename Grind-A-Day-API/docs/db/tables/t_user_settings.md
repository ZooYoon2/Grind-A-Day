# t_user_settings — 사용자 설정

[← DB 문서](../README.md) · 사용자마다 최대 1행 · API: `PUT /api/settings` ([study-records.md](../../api/study-records.md))

설정을 한 번도 저장하지 않은 사용자는 행이 없습니다. 이때는 클라이언트 기본값(웹 `backup.ts`의 `DEFAULT_SETTINGS`)을 씁니다.

| 컬럼 | 타입 | NULL | 키 | 설명 | 기본값 |
|---|---|---|---|---|---|
| `user_id` | bigint | X | PK, FK → [t_users](t_users.md) | 기본키이자 외래키라 1:1 이 보장됨 | |
| `timezone` | varchar(255) | X | | 학습일 계산에 쓰는 시간대 | `Asia/Seoul` |
| `day_start_hour` | integer | X | CHECK 0~23 | 이 시각 전은 전날 학습 | `4` |
| `daily_new_limit` | integer | X | | 하루 새 단어 | `12` |
| `review_cap` | integer | X | | 하루 복습 단어 상한 | `160` |
| `backlog_stop` | integer | X | | 밀린 복습이 이 이상이면 새 단어 중단 | `100` |
| `no_new_weekday` | integer | O | CHECK 0~6 | 새 단어를 쉬는 요일 (0 = 일). NULL = 없음 | NULL |
| `leech_threshold` | integer | X | | 난적으로 보는 오답 횟수 | `3` |
| `leech_daily_cap` | integer | X | | 난적 하루 최대 출제 | `5` |
| `tts_rate` | double precision | X | | 발음 속도 | `0.9` |
| `auto_advance_correct` | boolean | X | | 정답이면 자동으로 다음 문제 | `false` |
