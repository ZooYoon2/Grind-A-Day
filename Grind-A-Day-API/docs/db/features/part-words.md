# 기능: Part별 단어 보기

[← DB 문서](../README.md) · 상태: ✅ 1단계 (조회 API)

"Part 3 에는 어떤 단어가 어떤 순서로 있나"를 보여 주는 기능입니다. 학습 화면의 Part 목록과 단어 카드가 여기서 나옵니다.

## 관계도

![Part별 단어 보기 관계도](../diagrams/part-words.svg)

| 테이블 | 이 기능에서 하는 일 |
|---|---|
| [t_collections](../tables/t_collections.md) | Part 목록 (제목, 주제) |
| [t_collection_vocab_entries](../tables/t_collection_vocab_entries.md) | Part ↔ 단어 연결, Part 안 순서 |
| [t_vocab_entries](../tables/t_vocab_entries.md) | 단어 카드 내용 (`lemma`, 품사, 뜻, 연어, 팁) |
| [t_vocab_examples](../tables/t_vocab_examples.md) | 단어 카드의 예문 (API 에서는 `note.examples`) |

## 데이터 흐름

1. 웹이 시작할 때 `GET /api/collections`, `/api/collection-items`, `/api/items`를 각각 한 번씩 받습니다 ([api/content.md](../../api/content.md)).
2. 조인은 **서버가 아니라 브라우저**에서 합니다 (`Grind-A-Day-Web/src/engine/data.ts`의 `Index`).
3. 서버 API 는 대부분 테이블 하나를 그대로 돌려줍니다. 예외로 `/api/items`는 단어와 예문(`t_vocab_examples`)을 서버에서 묶어 `note` 객체로 내보냅니다 (쿼리 2번, N+1 없음).

## 같은 결과를 SQL 로

```sql
SELECT c.title, cv.position, v.lemma, v.meaning_ko
  FROM t_collections c
  JOIN t_collection_vocab_entries cv ON cv.collection_id = c.id
  JOIN t_vocab_entries v             ON v.id = cv.vocab_entry_id
 WHERE c.part_number = 3
 ORDER BY cv.position;
```
