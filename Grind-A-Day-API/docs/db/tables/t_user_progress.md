# t_user_progress — 단어별 진도

[← DB 문서](../README.md) · 사용자 × 배운 단어마다 1행 · 쓰는 기능: [복습 스케줄](../features/review-schedule.md)

아직 안 배운 단어는 행이 없습니다.

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `user_id` | bigint | X | PK, FK → [t_users](t_users.md) | | `1` |
| `vocab_entry_id` | bigint | X | PK, FK → [t_vocab_entries](t_vocab_entries.md) | API 에서는 `item_id` | `1` |
| `policy_id` | bigint | X | FK → [t_study_policies](t_study_policies.md) | 어떤 규칙으로 복습하나 | `1` |
| `status` | varchar(255) | X | CHECK | `active` 복습 중 / `done` 장기 기억 / `suspended` 쉼 | `active` |
| `due_date` | date | O | | 다음 복습일. `done`이면 NULL | `2026-12-29` |
| `card_state` | varchar(255) | X | CHECK | `learning` / `review` / `graduated` / `mastered` / `suspended` | `review` |
| `stage` | integer | X | CHECK 0~6 | SRS 단계 | `1` |
| `introduced_on` | date | X | | 처음 배운 학습일. 하루 새 단어 수를 셀 때 씀 | `2026-12-28` |
| `last_reviewed_at` | timestamptz | O | | 마지막 단계 판정 시각 | |
| `graduated_on`, `mastered_on` | date | O | | 6단계에 오른 날 / 장기 기억이 된 날 | |
| `review_count`, `lapse_count` | integer | X | | 단계 판정 횟수 / 1단계 이상에서 틀린 횟수 | `1`, `0` |
| `is_leech` | boolean | X | | 난적 | `false` |

- 처음 계획은 `stage` 이하를 `state`(JSON) 하나에 넣는 것이었습니다. 모든 행의 모양이 같고 `stage`로 집계할 일이 있어 [JSON 컬럼 기준](../README.md#json-컬럼을-쓰는-이유)에 맞지 않으므로 컬럼으로 나눴습니다. API 응답에서는 `state` 객체로 묶어 줍니다.
- 저장할 때 `last_reviewed_at`이 이미 저장된 것보다 옛날이면 무시합니다. 두 기기를 쓸 때 늦게 도착한 옛 요청이 새 진도를 덮지 않게 하려는 것입니다.

## 직접 넣기

기록을 잃어버린 사용자의 진도를 DB 에서 되살릴 때의 예입니다. Part 1~3 단어를 "2단계, 오늘 복습"으로 넣습니다. 이미 있는 단어는 그대로 둡니다. **운영 DB 에서는 먼저 백업합니다** ([backup.md](../backup.md)).

```sql
BEGIN;
INSERT INTO t_user_progress (user_id, vocab_entry_id, policy_id, status, due_date, card_state, stage,
                             introduced_on, review_count, lapse_count, is_leech)
SELECT 1, c.vocab_entry_id, 1, 'active', CURRENT_DATE, 'review', 2, CURRENT_DATE - 7, 2, 0, false
  FROM t_collection_vocab_entries c
 WHERE c.collection_id BETWEEN 1 AND 3
ON CONFLICT (user_id, vocab_entry_id) DO NOTHING;
-- 넣은 행 수를 확인하고 COMMIT 또는 ROLLBACK
```
