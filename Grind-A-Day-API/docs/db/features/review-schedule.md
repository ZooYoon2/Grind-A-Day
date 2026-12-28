# 기능: 복습 스케줄 (오늘 할 단어, 단계 이동)

[← DB 문서](../README.md) · 상태: 규칙과 진행 기록 저장 ✅ / 서버 계산(`GET /api/today`) ⬜ 3단계. 단계 계산은 아직 웹 `scheduler.ts`가 합니다

단어마다 "지금 몇 단계인지, 다음 복습일이 언제인지"를 기록하고, 채점 결과에 따라 단계를 올리거나 내리는 기능입니다. 오늘 학습할 카드 큐(`GET /api/today`)도 여기서 나옵니다.

## 관계도

![복습 스케줄 관계도](../diagrams/review-schedule.svg)

| 테이블 | 이 기능에서 하는 일 |
|---|---|
| [t_study_policies](../tables/t_study_policies.md) | 단계별 간격, 틀렸을 때 내려갈 단계, 단계별 문제 형태 |
| [t_vocab_entries](../tables/t_vocab_entries.md) | 진행 상태가 붙는 단어 |
| [t_user_progress](../tables/t_user_progress.md) | 단어별 단계, 다음 복습일 |
| [t_user_settings](../tables/t_user_settings.md) | 하루 새 단어 수, 복습 상한, 난적 기준 |
| [t_study_sessions](../tables/t_study_sessions.md), [t_attempts](../tables/t_attempts.md) | 하루 세션과 답안 |

## 단계 이동 규칙 (지금 웹 `scheduler.ts` 기준)

단계 이동은 문제 하나마다가 아니라 **한 단계의 시험(`stages[].tests`)을 모두 마친 뒤 1번** 일어납니다.

| 채점 결과 | 다음 단계 | 다음 복습일 |
|---|---|---|
| `correct`, `ungraded` | +1 | 오늘 + 새 단계의 `interval` |
| `slow_correct` | 그대로 | 오늘 + 지금 단계 `interval` (stage 0 이면 다음 날) |
| `near_miss` | 지금 단계의 `on_near_miss` | 오늘 + 옮겨 간 단계의 `interval` |
| `wrong` | 지금 단계의 `on_wrong` | 오늘 + 옮겨 간 단계의 `interval` |

- `wrong`이면 틀린 횟수(`lapse_count`)가 1 늘어납니다 (stage 0 에서 틀린 것은 세지 않음). 이 값이 `leech_threshold`(3) 이상이면 거머리 단어로 표시합니다.
- 단계 0 으로 가면 오늘 다시, 단계 6 을 통과하면 다 외운 단어(`mastered`)가 되어 더 이상 복습일이 없습니다.
- 단계별 간격·형태 표: [t_study_policies](../tables/t_study_policies.md#params-모양)
