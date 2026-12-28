# t_vocab_entries — 단어장 항목

[← DB 문서](../README.md) · 900행 · 쓰는 기능: [Part별 단어 보기](../features/part-words.md), [문제 풀기](../features/solve-question.md)

학습할 영어 표제어 하나가 한 행입니다. `vocab`는 vocabulary(어휘)의 줄임말이고, "단어장에 오른 항목"이라는 뜻입니다.
단어마다 하나뿐인 값은 모두 이 테이블의 컬럼이고, 여러 개일 수 있는 예문은 [`t_vocab_examples`](t_vocab_examples.md)에 있습니다 ([D-009](../../design/decisions.md)).
API 에서는 예전 이름 그대로 `/api/items`, `title`, `note`로 나갑니다 ([이름 대응표](../README.md#db-이름과-api-이름)).

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | 원본 순서(Part → 파일 순서)대로 1부터 | `1` |
| `lemma` | varchar(255) | X | UQ① | 표제어. 사전에 올리는 대표형 (동사는 원형, 명사는 단수) | `go`, `get up` |
| `part_of_speech` | varchar(255) | X | UQ①, CHECK | 품사 (아래 허용 값) | `verb` |
| `meaning_ko` | varchar(255) | X | | 한국어 뜻. 뜻이 여럿이면 쉼표로 묶여 있음 | `가져가다, (교통수단을) 타다` |
| `collocation` | varchar(255) | X | | 자주 같이 쓰는 짝 표현 | `go shopping` |
| `collocation_ko` | varchar(255) | X | | 그 뜻 | `쇼핑하러 가다` |
| `topic` | varchar(255) | X | | 주제 (33종류) | `core_verbs` |
| `tip_ko` | text | X | | 학습 팁. 해설 본문에도 쓰임 | `과거형은 went …` |

## 제약

| 이름 | 종류 | 내용 | 막는 것 |
|---|---|---|---|
| `uq_vocab_entries_lemma_part_of_speech` | UNIQUE ① | (`lemma`, `part_of_speech`) | 같은 단어를 두 번 넣기. **철자만 같고 품사가 다르면 허용** (`light` 명사 / `light` 형용사 = 동형이의어) |
| `ck_vocab_entries_part_of_speech` | CHECK | `part_of_speech`가 아래 10개 중 하나 | 오타 품사 (`verbb`) |

허용 품사: `verb`, `noun`, `adjective`, `adverb`, `preposition`, `conjunction`, `phrasal verb`, `pronoun`, `determiner`, `interjection`. 지금 쓰이는 건 앞의 6개와 `phrasal verb`입니다.
생성기(`build-data.mjs`)도 같은 목록으로 검사합니다. 생성기는 "DB 에 넣기 전에 친절한 오류", CHECK 는 "어떤 경로로 넣든 마지막 방어선"입니다.

## 이 테이블을 가리키는 외래키

- [`t_vocab_examples.vocab_entry_id`](t_vocab_examples.md) — 이 단어의 예문
- [`t_collection_vocab_entries.vocab_entry_id`](t_collection_vocab_entries.md) — 이 단어가 들어 있는 Part
- [`t_question_vocab_entries.vocab_entry_id`](t_question_vocab_entries.md) — 이 단어를 묻는 문제

## 아직 나누지 않은 것 (2단계)

- `meaning_ko`의 쉼표로 묶인 여러 뜻 → 뜻(sense) 테이블
- 변화형(go → went, gone)은 지금 `tip_ko` 문장과 예문의 `blank`에만 있음 → 변화형 테이블
- `topic`은 자유 문자열 → 필요하면 주제 테이블 + FK

배경 개념: 작업 공간 공부 노트 `docs/db-modeling-vocabulary.md`.

## 확인

```sql
SELECT id, lemma, part_of_speech, meaning_ko FROM t_vocab_entries ORDER BY id LIMIT 10;
SELECT part_of_speech, count(*) FROM t_vocab_entries GROUP BY 1 ORDER BY 2 DESC;   -- 품사별 개수
\d t_vocab_entries                                                                  -- 제약까지 보기 (psql)
```
