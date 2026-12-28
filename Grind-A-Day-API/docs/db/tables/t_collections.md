# t_collections — Part 묶음

[← DB 문서](../README.md) · 30행 · 쓰는 기능: [Part별 단어 보기](../features/part-words.md)

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | `part_number`와 같은 값 | `1` |
| `type` | varchar(255) | X | | 묶음 종류. 지금은 `part`뿐 | `part` |
| `part_number` | integer | X | | Part 번호. 날짜가 아님 (API 에서는 `part_no`) | `1` |
| `title` | varchar(255) | X | | 표시 이름 | `Part 1` |
| `topics` | jsonb | X | | 그 Part 단어의 주제 (최대 3개, 문자열 배열) | `["core_verbs", ...]` |

V1·V2 는 `day_number`, `Day 1`로 만들고 `V4__rename_day_to_part.sql`이 지금 이름으로 바꿨습니다 ([D-013](../../design/decisions.md)).

## 이 테이블을 가리키는 외래키

- [`t_collection_vocab_entries.collection_id`](t_collection_vocab_entries.md) — 이 Part 에 담긴 단어

## 확인

```sql
SELECT id, title, topics FROM t_collections ORDER BY part_number;
```
