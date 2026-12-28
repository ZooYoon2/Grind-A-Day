# t_collection_vocab_entries — Part ↔ 단어장 항목 (연결 테이블)

[← DB 문서](../README.md) · 900행 · 쓰는 기능: [Part별 단어 보기](../features/part-words.md)

API 에서는 예전 이름 그대로 `/api/collection-items`, `item_id`로 나갑니다 ([이름 대응표](../README.md#db-이름과-api-이름)).

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `collection_id` | bigint | X | PK, FK → [`t_collections.id`](t_collections.md) | | `1` |
| `vocab_entry_id` | bigint | X | PK, FK → [`t_vocab_entries.id`](t_vocab_entries.md) | | `1` |
| `position` | integer | X | | 그 Part 안에서의 순서 (1부터) | `1` |

## 키·인덱스

- **기본키:** (`collection_id`, `vocab_entry_id`) 복합키
- **인덱스:** `idx_collection_vocab_entries_vocab_entry_id (vocab_entry_id)` — "이 단어는 몇 Part 에 있나" 조회용

## 왜 연결 테이블인가

`t_vocab_entries`에 `part_number` 컬럼을 두면 단어 하나가 Part 하나에만 속할 수 있습니다. 같은 단어를 복습 묶음·주제 묶음에도 넣을 수 있게 N:M 으로 열어 두었습니다. 순서(`position`)는 "묶음 안에서의 순서"라 단어가 아니라 연결에 붙는 값이므로 여기 있습니다.

## 확인

```sql
SELECT v.lemma, cv.position FROM t_collection_vocab_entries cv JOIN t_vocab_entries v ON v.id = cv.vocab_entry_id
 WHERE cv.collection_id = 1 ORDER BY cv.position;     -- Part 1 단어 순서대로
```
