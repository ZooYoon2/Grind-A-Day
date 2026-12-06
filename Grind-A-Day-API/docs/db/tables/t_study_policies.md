# t_study_policies — 복습(SRS) 규칙

[← DB 문서](../README.md) · 1행 · 쓰는 기능: [복습 스케줄](../features/review-schedule.md)

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | | `1` |
| `name` | varchar(255) | X | | 규칙 이름 | `vocab_srs_v1` |
| `type` | varchar(255) | X | | 규칙 종류 (API 에서는 `policy_type`) | `srs_stage` |
| `params` | jsonb | X | | 단계 정의 (아래) | |

## 외래키

지금은 이 테이블과 이어진 테이블이 없습니다. 3단계에서 `user_progress.policy_id`가 이 테이블을 가리킵니다.

## `params` 모양

값은 `content/build-data.mjs`의 `POLICY`에서 옵니다.

```json
{
  "stages": [
    { "stage": 0, "label": "당일", "interval": 0, "on_wrong": 0, "on_near_miss": 0, "tests": ["mc_en_ko", "mc_ko_en"] },
    { "stage": 1, "label": "+1일", "interval": 1, "on_wrong": 1, "on_near_miss": 1, "tests": ["mc_en_ko", "listen_pick"] },
    "... stage 6 (+60일) 까지"
  ],
  "slow_ms": 8000,
  "leech_threshold": 3
}
```

| 키 | 뜻 |
|---|---|
| `stages[].interval` | 직전 성공 복습일로부터 며칠 뒤 다시 볼지 |
| `stages[].on_wrong` / `on_near_miss` | 틀렸을 때 / 아깝게 틀렸을 때 내려갈 단계 |
| `stages[].tests` | 그 단계에서 낼 문제 형태 ([`t_questions.type`](t_questions.md) 값) |
| `slow_ms` | 제한 시간(ms). 넘겨서 맞히면 `slow_correct` → 단계가 오르지 않고 그대로 |
| `leech_threshold` | 틀린 횟수(`lapse_count`)가 이 이상이면 거머리 단어(`is_leech`)로 표시 |

| 단계 | 간격 | 틀림 → | 아깝게 틀림 → | 문제 형태 |
|:-:|---|:-:|:-:|---|
| 0 | 당일 | 0 | 0 | `mc_en_ko`, `mc_ko_en` |
| 1 | +1일 | 1 | 1 | `mc_en_ko`, `listen_pick` |
| 2 | +3일 | 1 | 1 | `spell_hint` |
| 3 | +7일 | 1 | 2 | `cloze_typed` |
| 4 | +14일 | 2 | 3 | `spell_nohint`, `speak_read` |
| 5 | +30일 (습득 시험) | 3 | 4 | `cloze_fresh`, `speak_sentence` |
| 6 | +60일 (생존 확인) | 4 | 5 | `cloze_fresh` |

stage 6 을 통과하면 다 외운 단어(mastered)입니다. 단계 이동 로직의 원본은 웹 저장소 `Grind-A-Day-Web/src/engine/scheduler.ts`입니다.

## 확인

```sql
SELECT jsonb_pretty(params) FROM t_study_policies WHERE id = 1;
```
