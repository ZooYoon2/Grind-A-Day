# 도메인 모델

시드 데이터(`src/main/resources/seed/*.json`)와 프론트엔드 타입(`Grind-A-Day-Web/src/engine/types.ts`)은 처음부터 **DB 테이블 모양**으로 설계되어 있습니다. JSON 파일 하나가 테이블 하나에 해당합니다.

## 관계도

```
collections ──< collection_items >── items ──< question_items >── questions ──< explanations
 (Day 1~30)                          (단어)                        (문제 9종)     (해설)

study_policies   (SRS 단계 규칙: 간격, 오답 시 내려갈 단계, 단계별 시험 형태)

── 사용자 데이터 (현재 브라우저 localStorage → 서버 DB로 이전 예정) ──
users ──< user_progress   (단어별 단계, 다음 복습일)
      ──< attempts        (답안 1건 = 1행, 채점 결과)
      ──< study_sessions  (하루 학습 세션)
      ──  user_settings
```

`──<` 는 1:N 관계입니다. `collection_items`, `question_items`는 N:M을 풀어 주는 연결 테이블입니다.

## 콘텐츠 테이블

| 테이블 | 행 수 | 핵심 컬럼 |
|---|---|---|
| items | 900 | `id`, `item_type`, `title`(단어), `note`(JSON: 뜻·예문·연어·팁) |
| questions | 8,100 | `id`, `format`, `answer_type`, `prompt`(JSON), `answer_key`(JSON), `difficulty`, `status`, `version` |
| question_items | 8,100 | `question_id`, `item_id`, `role` |
| explanations | 6,300 | `id`, `question_id`, `kind`, `target`, `body`, `reveal_when` |
| study_policies | 1 | `id`, `name`, `policy_type`, `params`(JSON: stages[], slow_ms, leech_threshold) |
| collections | 30 | `id`, `type`, `day_no`, `title`, `topics` |
| collection_items | 900 | `collection_id`, `item_id`, `position` |

### id 규칙
- `item.id`는 원본 순서(Day → 파일 순서)대로 1부터 매겨집니다.
- `question.id = item.id × 10 + 형태 번호(1~9)` — 예를 들어 단어 1번의 문제는 11~19번입니다.

## 사용자 테이블 (3단계에서 구현)

| 테이블 | 핵심 컬럼 |
|---|---|
| user_progress | `user_id`, `item_id`, `policy_id`, `status`, `due_date`, `state`(JSON: stage, card_state, review_count, lapse_count …) |
| attempts | `user_id`, `question_id`, `session_id`, `outcome`, `score`, `response`(JSON), `grade_detail`(JSON), `response_ms`, `created_at` |
| study_sessions | `user_id`, `study_date`, `started_at`, `ended_at`, `new_count`, `review_count` |
| user_settings | `timezone`, `day_start_hour`, `daily_new_limit`, `review_cap`, `backlog_stop`, `leech_threshold` … |

## JSON 컬럼을 쓰는 이유

`note`, `prompt`, `answer_key`, `params`는 **문제 유형마다 모양이 다른 값**입니다. 예를 들어 선택형 문제의 `prompt`에는 `choices`가 있고, 빈칸 문제에는 `sentence`가 있습니다.
이런 값을 모두 컬럼으로 정규화하면 형태마다 테이블이 늘어나거나 대부분 비어 있는 컬럼이 생기므로, 일단 JSON 컬럼으로 둡니다.

정규화와 JSON 컬럼의 트레이드오프, 그리고 JPA에서 JSON을 매핑하는 방법은 1단계를 구현할 때 학습 노트로 정리합니다.
