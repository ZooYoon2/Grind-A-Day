# t_collections — Day 묶음

[← DB 문서](../README.md) · 30행 · 쓰는 기능: [Day별 단어 보기](../features/day-words.md)

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | `day_number`와 같은 값 | `1` |
| `type` | varchar(255) | X | | 묶음 종류. 지금은 `day_pack`뿐 | `day_pack` |
| `day_number` | integer | X | | 며칠째 (API 에서는 `day_no`) | `1` |
| `title` | varchar(255) | X | | 표시 이름 | `Day 1` |
| `topics` | jsonb | X | | 그날 단어의 주제 (최대 3개, 문자열 배열) | `["core_verbs", ...]` |

## 이 테이블을 가리키는 외래키

- [`t_collection_vocab_entries.collection_id`](t_collection_vocab_entries.md) — 이 Day 에 담긴 단어

## 확인

```sql
SELECT id, title, topics FROM t_collections ORDER BY day_number;
```
