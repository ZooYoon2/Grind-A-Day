# t_vocab_examples — 단어장 예문

[← DB 문서](../README.md) · 1,800행 (단어 900 × 2) · 쓰는 기능: [Part별 단어 보기](../features/part-words.md), [문제 풀기](../features/solve-question.md)

단어장 항목 하나에 딸린 예문입니다. 단어 1 : 예문 N 이라 [`t_vocab_entries`](t_vocab_entries.md)의 컬럼이 아니라 자식 테이블로 둡니다 ([D-009](../../design/decisions.md)).
이름에 `vocab`를 붙인 이유: `examples`처럼 범용 단어를 단독으로 쓰지 않습니다 ([이름 규칙](../README.md#이름-규칙)).
API 에는 테이블이 따로 나가지 않고, `/api/items`의 `note.examples[]` 안에 들어갑니다 (`type` → `role`, `sentence` → `en`, `sentence_ko` → `ko`).

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | `vocab_entry.id × 10 + 순번` (primary 1, fresh 2) | `11`, `12` |
| `vocab_entry_id` | bigint | X | FK → [`t_vocab_entries.id`](t_vocab_entries.md), UQ① | 어느 단어의 예문인가 | `1` |
| `type` | varchar(255) | X | UQ①, CHECK | `primary` 학습용 / `fresh` 습득 시험(`cloze_fresh`)용 처음 보는 문장 | `primary` |
| `sentence` | text | X | | 영어 문장 | `I usually go to the gym after work on weekdays.` |
| `sentence_ko` | text | X | | 번역 | `나는 평일에 보통 퇴근 후 헬스장에 간다.` |
| `blank` | varchar(255) | X | | 빈칸 문제에서 뚫을 **실제 형태** (변형된 꼴일 수 있음) | `go`, `went` |

## 제약·인덱스

| 이름 | 종류 | 내용 |
|---|---|---|
| `uq_vocab_examples_vocab_entry_id_type` | UNIQUE ① | 한 단어에 같은 종류 예문은 하나. 예문을 늘리게 되면 이 제약을 풀고 순서 컬럼을 둡니다 |
| `ck_vocab_examples_type` | CHECK | `type`은 `primary` / `fresh` |
| (FK) | 외래키 | 없는 단어의 예문은 못 넣음 |

**`vocab_entry_id` 인덱스를 따로 만들지 않았습니다.** UNIQUE 제약이 (`vocab_entry_id`, `type`) 인덱스를 자동으로 만들고, 복합 인덱스는 **앞 컬럼만으로** 찾을 때도 쓰입니다 ("단어 1번의 예문" = `WHERE vocab_entry_id = 1`). 반대로 `type`만으로 찾을 때는 쓰이지 않습니다.

## `blank`가 왜 따로 있나

`go`의 fresh 예문은 "Last weekend I **went** to the beach…"입니다. 빈칸을 `go`로 찾으면 문장에 없으니, 생성기가 문장에서 실제로 찾은 형태(`went`)를 저장합니다. 이 값이 빈칸 문제(`cloze_typed`, `cloze_fresh`)의 정답입니다.

## 앱에서 읽는 법

`ContentController.toItemDtos()`가 단어 목록의 id 로 예문을 **한 번에**(`WHERE vocab_entry_id IN (…)`) 읽고, 메모리에서 단어별로 묶습니다. 단어마다 예문을 따로 조회하면 900개 목록에 쿼리가 901번 나갑니다 (N+1 문제).

## 확인

```sql
SELECT v.lemma, e.type, e.blank, e.sentence
  FROM t_vocab_examples e JOIN t_vocab_entries v ON v.id = e.vocab_entry_id
 WHERE v.id = 1 ORDER BY e.id;
SELECT count(*) FROM t_vocab_examples WHERE blank <> (SELECT lemma FROM t_vocab_entries WHERE id = vocab_entry_id);  -- 변형된 꼴로 뚫는 예문 수
```
