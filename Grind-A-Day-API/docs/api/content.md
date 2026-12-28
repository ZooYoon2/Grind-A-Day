# 학습 콘텐츠 조회 API (1단계)

프론트엔드가 앱을 시작할 때 `Grind-A-Day-Web/src/engine/data.ts`가 아래 8개를 **동시에** 호출합니다(`Promise.all`).
하나라도 실패하면 앱이 뜨지 않으므로, 1단계에서는 8개를 모두 구현해야 합니다.

- 모두 `GET`이고 파라미터가 없으며, 성공하면 `200 OK`를 돌려줍니다.
- 응답 필드는 snake_case 이고, jsonb 컬럼은 JSON 객체 그대로 나갑니다. `/api/items`의 `note`는 jsonb 가 아니라 서버가 컬럼과 예문 테이블을 묶어 만든 객체입니다 (D-009).
- 데이터는 Flyway `V2__seed_content.sql`이 넣은 것입니다 ([content-pipeline.md](../db/content-pipeline.md)).
- 프론트 타입 정의: `Grind-A-Day-Web/src/engine/types.ts`
- 응답 필드 이름은 DB 컬럼 이름과 다를 수 있습니다 (예: DB `lemma` → 응답 `title`). 대응표: [db/README.md](../db/README.md#db-이름과-api-이름)

| URL | DB 테이블 | 응답 타입 (`types.ts`) | 개수 |
|---|---|---|---|
| `/api/items` | `t_vocab_entries` + `t_vocab_examples` | `Item[]` | 900 |
| `/api/questions` | `t_questions` | `Question[]` | 8,100 |
| `/api/question-items` | `t_question_vocab_entries` | `QuestionItem[]` | 8,100 |
| `/api/explanations` | `t_explanations` | `Explanation[]` | 6,300 |
| `/api/study-policies` | `t_study_policies` | `StudyPolicy[]` | 1 |
| `/api/collections` | `t_collections` | `Collection[]` | 30 |
| `/api/collection-items` | `t_collection_vocab_entries` | `CollectionItem[]` | 900 |
| `/api/meta` | (각 테이블 개수) | `Dataset['meta']` = `{ counts }` | 객체 1개 |

단건 조회도 있습니다: `/api/items/{id}`, `/api/questions/{id}`, `/api/collections/{id}`, `/api/collections/{id}/items` (없는 id 는 `404`).

## 응답 예시

### `GET /api/items`
```json
[
  {
    "id": 1,
    "item_type": "vocab",
    "title": "go",
    "note": {
      "pos": "verb",
      "meaning_ko": "가다",
      "collocation": "go shopping",
      "collocation_ko": "쇼핑하러 가다",
      "examples": [
        { "role": "primary", "en": "I usually go to the gym after work on weekdays.", "ko": "...", "blank": "go" },
        { "role": "fresh",   "en": "Last weekend I went to the beach with my friends.", "ko": "...", "blank": "went" }
      ],
      "tip_ko": "과거형은 went, 과거분사는 gone ...",
      "category": "basic", "level": 1, "topic": "core_verbs"   // category·level 은 DB 에 없음. 고정값 (D-009)
    }
  }
]
```

### `GET /api/questions`
```json
[
  {
    "id": 11,
    "format": "mc_en_ko",
    "answer_type": "choice",
    "prompt": { "stem": "go", "pos": "verb", "choices": { "A": "자다", "B": "먹다", "C": "앉다", "D": "가다" }, "time_limit_ms": 8000 },
    "answer_key": { "correct": ["D"] },
    "difficulty": 1, "status": "approved", "version": 1
  }
]
```

### `GET /api/meta`
```json
{ "counts": { "items": 900, "questions": 8100, "explanations": 6300, "parts": 30 } }
```
- 요청마다 DB 에서 셉니다. 웹 설정 화면 하단 표시가 이 주소를 씁니다. (헬스체크는 DB 를 거치지 않는 `/api/health`로 옮겼습니다 — [README.md](README.md#운영), [decisions.md D-006](../design/decisions.md#d-006-헬스체크는-db-를-안-거치는-apihealth로))
- 2026-11-30 변경: `schema_version`, `generated_at` 삭제 ([decisions.md D-005](../design/decisions.md#d-005-apimeta는-db-에서-센-개수만)).

### `GET /api/collections`
```json
[
  { "id": 1, "type": "part", "part_no": 1, "title": "Part 1", "topics": ["core_verbs"] }
]
```
- 단어 30개씩 나눈 묶음입니다. 하루에 배우는 양은 설정(`daily_new_limit`)이 정하므로 Part 번호는 날짜와 상관없습니다.
- 2026-12-28 변경: `day_no` → `part_no`, `type` `day_pack` → `part`, `title` `Day 1` → `Part 1`, `/api/meta`의 `counts.days` → `counts.parts` ([decisions.md D-013](../design/decisions.md)).

## 구현 시 주의점

- **snake_case**: Kotlin 프로퍼티는 보통 `itemType`(camelCase)이므로 `@JsonProperty` 또는 Jackson 전역 네이밍 설정이 필요합니다.
- **`answer_key` 노출**: 1단계에서는 프론트가 브라우저에서 채점하므로 정답을 그대로 내려줍니다. 2단계에서 서버 채점으로 바꿀 때 응답에서 빼야 합니다.
- **응답 크기**: `questions`는 8,100건이라 응답이 큽니다. 지금은 전체를 내려주고, 나중에 Part별 조회나 페이징으로 개선할지 검토합니다.
