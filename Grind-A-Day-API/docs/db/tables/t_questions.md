# t_questions — 문제

[← DB 문서](../README.md) · 8,100행 (단어 900 × 형태 9) · 쓰는 기능: [문제 풀기](../features/solve-question.md), [답안 제출·채점](../features/submit-attempt.md)

| 컬럼 | 타입 | NULL | 키 | 설명 | 값 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | `vocab_entry.id × 10 + 형태 번호` | `11`~`19` (단어 1번) |
| `type` | varchar(255) | X | | 문제 형태 9종 (아래 표). API 에서는 `format` | `mc_en_ko` … |
| `answer_type` | varchar(255) | X | | 채점 방식 | `choice` / `exact_text` / `ungraded` |
| `prompt` | jsonb | X | | 화면에 보여 줄 내용. 형태마다 모양이 다름 | |
| `answer_key` | jsonb | X | | 정답 정보. 채점 방식마다 모양이 다름 | |
| `difficulty` | integer | X | | 난이도. 지금은 모두 `1` | `1` |
| `status` | varchar(255) | X | | 출제 가능 여부. 지금은 모두 `approved` | `approved` |
| `version` | integer | X | | 문제 내용 버전. 지금은 모두 `1` | `1` |

## 이 테이블을 가리키는 외래키

- [`t_question_vocab_entries.question_id`](t_question_vocab_entries.md) — 이 문제가 묻는 단어
- [`t_explanations.question_id`](t_explanations.md) — 이 문제의 해설

## 형태(`type`)와 `prompt` 모양

| 번호 | `type` | `answer_type` | `prompt` 주요 키 |
|---|---|---|---|
| 1 | `mc_en_ko` 영→한 4지선다 | choice | `stem`(단어), `pos`, `choices`{A~D}, `time_limit_ms` |
| 2 | `mc_ko_en` 한→영 4지선다 | choice | `stem`(뜻), `pos`, `choices`, `time_limit_ms` |
| 3 | `listen_pick` 듣고 고르기 | choice | `tts_text`, `choices`, `time_limit_ms` |
| 4 | `spell_hint` 철자(힌트) | exact_text | `stem`, `pos`, `hint`(첫 글자), `pattern`(`w___ __`), `time_limit_ms` |
| 5 | `cloze_typed` 예문 빈칸 | exact_text | `sentence`(`____` 포함), `sentence_ko`, `hint`, `time_limit_ms` |
| 6 | `spell_nohint` 철자(힌트 없음) | exact_text | `stem`, `pos`, `time_limit_ms` |
| 7 | `cloze_fresh` 새 예문 빈칸 | exact_text | `sentence`, `sentence_ko`, `hint`, `time_limit_ms` |
| 8 | `speak_read` 소리 내어 읽기 | ungraded | `text`, `text_ko`, `target` |
| 9 | `speak_sentence` 문장 만들어 말하기 | ungraded | `word`, `meaning_ko`, `model`, `instruction` |

`time_limit_ms`는 모두 `8000`입니다 ([t_study_policies](t_study_policies.md)의 `slow_ms`와 같은 값).

## `answer_key` 모양

| `answer_type` | `answer_key` |
|---|---|
| `choice` | `{"correct": ["B"]}` |
| `exact_text` | `{"accepted": ["go"], "case_sensitive": false, "allow_typo": 1}` — 대소문자 무시. 오타가 `allow_typo`글자 이내면 정답이 아니라 **아깝게 틀림**(`near_miss`, 0.5점). 3글자 이하 단어는 오타를 봐주지 않음 |
| `ungraded` | `{}` — 채점하지 않음 |

> 지금은 조회 API 가 `answer_key`까지 그대로 내려줍니다. 2단계에서 서버 채점을 만들면 응답에서 뺍니다 ([답안 제출·채점](../features/submit-attempt.md)).

## 확인

```sql
SELECT type, count(*) FROM t_questions GROUP BY type;
SELECT prompt, answer_key FROM t_questions WHERE id = 14;   -- 단어 1번의 spell_hint
```
