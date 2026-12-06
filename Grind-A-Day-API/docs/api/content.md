# 학습 콘텐츠 조회 API (1단계)

프론트엔드가 앱을 시작할 때 `Grind-A-Day-Web/src/engine/data.ts`가 아래 8개를 **동시에** 호출합니다(`Promise.all`).
하나라도 실패하면 앱이 뜨지 않으므로, 1단계에서는 8개를 모두 구현해야 합니다.

- 모두 `GET`이고 파라미터가 없으며, 성공하면 `200 OK`를 돌려줍니다.
- 응답 모양은 `src/main/resources/seed/<파일>.json`과 **완전히 같아야** 합니다.
- 프론트 타입 정의: `Grind-A-Day-Web/src/engine/types.ts`

| URL | 응답 원본 | 응답 타입 (`types.ts`) | 개수 |
|---|---|---|---|
| `/api/items` | `items.json` | `Item[]` | 900 |
| `/api/questions` | `questions.json` | `Question[]` | 8,100 |
| `/api/question-items` | `question_items.json` | `QuestionItem[]` | 8,100 |
| `/api/explanations` | `explanations.json` | `Explanation[]` | 6,300 |
| `/api/study-policies` | `study_policies.json` | `StudyPolicy[]` | 1 |
| `/api/collections` | `collections.json` | `Collection[]` | 30 |
| `/api/collection-items` | `collection_items.json` | `CollectionItem[]` | 900 |
| `/api/meta` | `meta.json` | `{ schema_version, generated_at, counts }` | 객체 1개 |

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
      "category": "basic", "level": 1, "topic": "core_verbs"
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
{ "schema_version": 1, "generated_at": "2026-11-24T13:16:05.718Z",
  "counts": { "items": 900, "questions": 8100, "explanations": 6300, "days": 30 } }
```

## 구현 시 주의점

- **snake_case**: Kotlin 프로퍼티는 보통 `itemType`(camelCase)이므로 `@JsonProperty` 또는 Jackson 전역 네이밍 설정이 필요합니다.
- **`answer_key` 노출**: 1단계에서는 프론트가 브라우저에서 채점하므로 정답을 그대로 내려줍니다. 2단계에서 서버 채점으로 바꿀 때 응답에서 빼야 합니다.
- **응답 크기**: `questions`는 8,100건이라 응답이 큽니다. 지금은 전체를 내려주고, 나중에 Day별 조회나 페이징으로 개선할지 검토합니다.
