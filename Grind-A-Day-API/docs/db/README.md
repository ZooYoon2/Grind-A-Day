# DB 문서

- **정의 위치:** `src/main/resources/db/migration/V1__schema.sql` (테이블, 직접 작성), `V2__seed_content.sql` (콘텐츠 데이터, 자동 생성), `V3__user_tables.sql` (사용자와 학습 기록), `V4__rename_day_to_part.sql` (Day → Part 이름 변경)
- **엔티티:** `content/ContentEntities.kt`, `user/UserEntities.kt`, `study/StudyEntities.kt` — 기동할 때 `ddl-auto=validate`가 엔티티와 실제 테이블 모양을 비교하고, 다르면 서버가 뜨지 않습니다.
- 조회 API 하나가 테이블 하나에 해당합니다. 다만 **API 응답 필드 이름은 DB 이름과 다를 수 있습니다** ([DB 이름과 API 이름](#db-이름과-api-이름)).

## 기능별 관계도 — `features/`

기능 하나에 쓰이는 테이블만 그린 관계도와, 그 기능이 어떤 컬럼을 어떻게 쓰는지.

| 기능 | 테이블 | 상태 |
|---|---|---|
| [Part별 단어 보기](features/part-words.md) | t_collections, t_collection_vocab_entries, t_vocab_entries, t_vocab_examples | ✅ 1단계 |
| [문제 풀기](features/solve-question.md) | t_vocab_entries, t_vocab_examples, t_question_vocab_entries, t_questions, t_explanations | ✅ 1단계 |
| [답안 제출·채점](features/submit-attempt.md) | t_questions, t_explanations, t_attempts, t_study_sessions | 저장 ✅ / 서버 채점 ⬜ 2단계 |
| [복습 스케줄](features/review-schedule.md) | t_study_policies, t_vocab_entries, t_user_progress, t_user_settings, t_users | 저장 ✅ / 서버 계산 ⬜ 3단계 |

## 테이블별 스키마 — `tables/`

컬럼·타입·NULL·키·인덱스·값 예시. **콘텐츠 테이블 8개**는 앱이 읽기만 하고, **사용자 테이블 5개**는 앱이 계속 씁니다.

| 테이블 | 행 수 | 무엇 | 기본키 | 외래키 |
|---|---|---|---|---|
| [t_vocab_entries](tables/t_vocab_entries.md) | 900 | 단어장 항목 (표제어·품사·뜻·연어·팁) | `id` | — |
| [t_vocab_examples](tables/t_vocab_examples.md) | 1,800 | 단어장 예문 (단어당 2개) | `id` | → t_vocab_entries |
| [t_questions](tables/t_questions.md) | 8,100 | 문제 (단어당 9형태) | `id` | — |
| [t_question_vocab_entries](tables/t_question_vocab_entries.md) | 8,100 | 문제 ↔ 단어 연결 | (`question_id`, `vocab_entry_id`) | → t_questions, → t_vocab_entries |
| [t_explanations](tables/t_explanations.md) | 6,300 | 문제 해설 | `id` | → t_questions |
| [t_collections](tables/t_collections.md) | 30 | Part 1~30 묶음 | `id` | — |
| [t_collection_vocab_entries](tables/t_collection_vocab_entries.md) | 900 | Part ↔ 단어 연결 | (`collection_id`, `vocab_entry_id`) | → t_collections, → t_vocab_entries |
| [t_study_policies](tables/t_study_policies.md) | 1 | 복습(SRS) 규칙 | `id` | — |
| [t_users](tables/t_users.md) | 사용자 수 | 사용자 | `id` | — |
| [t_user_settings](tables/t_user_settings.md) | 사용자당 최대 1 | 설정 | `user_id` | → t_users |
| [t_user_progress](tables/t_user_progress.md) | 배운 단어 수 | 단어별 진도 | (`user_id`, `vocab_entry_id`) | → t_users, → t_vocab_entries, → t_study_policies |
| [t_study_sessions](tables/t_study_sessions.md) | 학습 횟수 | 학습 세션 | `id` | → t_users |
| [t_attempts](tables/t_attempts.md) | 푼 답안 수 | 답안 기록 | `id` | → t_users, → t_questions, → t_study_sessions |

## 운영

| 문서 | 내용 |
|---|---|
| [content-pipeline.md](content-pipeline.md) | 콘텐츠 원본(`vocab_raw.json`) → 생성기 → Flyway → DB, 콘텐츠 바꾸는 법 |
| [backup.md](backup.md) | DB 백업·복원 — `backup.sh`/`restore.sh`, 자동 실행, 복원 훈련 |

## 전체 관계도

![전체 관계도](diagrams/overview.svg)

콘텐츠 테이블만 그렸습니다. `t_study_policies`는 `t_user_progress.policy_id`가 가리킵니다. 컬럼까지 보려면 위 기능별 관계도를 보세요.

## 이름 규칙

*2026-12-05 정함 · [decisions.md D-008](../design/decisions.md), 2026-12-06 범용 단어·제약 이름 추가 (D-009)*

| 대상 | 규칙 | 예 |
|---|---|---|
| 모든 이름 | 소문자 snake_case. PostgreSQL 은 따옴표 없는 대문자를 소문자로 바꾸므로 대문자를 쓰지 않습니다 | `part_number` |
| 테이블 | `t_` 접두어 + 복수형 | `t_questions` |
| 범용 단어 | 단독으로 쓰지 않고 **소속을 앞에** 붙입니다. `examples`, `items`, `notes`처럼 무엇의 것인지 이름만으로 알 수 없는 단어 | `t_vocab_examples` (`t_examples` 아님) |
| 연결 테이블 (N:M) | `t_<A>_<B>` (B 는 복수형) | `t_question_vocab_entries` |
| 외래키 컬럼 | `<가리키는 대상 단수>_id` | `vocab_entry_id` |
| 분류 컬럼 ("정해진 값 중 하나") | `type` 으로 통일 (`kind`, `format`, `<테이블>_type` 쓰지 않음) | `t_questions.type` |
| 약어 | 쓰지 않습니다. 예외: `id`, 언어 표시 `_ko`, `vocab` | `part_of_speech` (`pos` 아님) |
| 인덱스 | `idx_<테이블에서 t_ 뺀 이름>_<컬럼>` | `idx_explanations_question_id` |
| UNIQUE · CHECK 제약 | `uq_…` · `ck_…` (뒤는 인덱스와 같음) | `uq_vocab_entries_lemma_part_of_speech`, `ck_vocab_examples_type` |

Kotlin 엔티티는 `t_` 없이 단수 PascalCase(`VocabEntry`), 속성은 camelCase(`partNumber`)이고 `@Table`·`@Column`이 DB 이름과 잇습니다.

## DB 이름과 API 이름

DB 이름을 정리하면서(D-008) **API 응답은 예전 이름을 유지했습니다.** 웹 클라이언트를 바꾸지 않기 위해서이고, 이름을 바꾸는 일은 `ContentController.kt`의 DTO 변환(`toDto()`)이 맡습니다. API 이름까지 맞추는 일은 웹 저장소와 함께 따로 진행합니다.

| DB (테이블.컬럼) | API (경로 / 필드) |
|---|---|
| `t_vocab_entries` | `/api/items` |
| `t_vocab_entries.lemma` | `title` |
| `t_vocab_entries`의 `part_of_speech`·`meaning_ko`·`collocation`·`collocation_ko`·`topic`·`tip_ko` | `note.pos`·`note.meaning_ko`·… (`note` 객체로 묶어 조립, D-009) |
| `t_vocab_examples` (`type`, `sentence`, `sentence_ko`, `blank`) | `note.examples[]` (`role`, `en`, `ko`, `blank`) |
| (없음 — 지움) | `note.category` = `"basic"`, `note.level` = `1` 고정 |
| (없음 — 지움) | `item_type` = `"vocab"` 고정 |
| `t_questions.type` | `format` |
| `t_question_vocab_entries` | `/api/question-items` |
| `t_question_vocab_entries.vocab_entry_id` | `item_id` |
| (없음 — 지움) | `role` = `"tests"` 고정 |
| `t_explanations.type` | `kind` |
| (없음 — 지움) | `target` = `null`, `reveal_when` = `"after_attempt"` 고정 |
| `t_study_policies.type` | `policy_type` |
| `t_collections.part_number` | `part_no` |
| `t_collection_vocab_entries` | `/api/collection-items` |
| `t_collection_vocab_entries.vocab_entry_id` | `item_id` |
| `t_user_progress.vocab_entry_id` | `user_progress[].item_id` |
| `t_user_progress`의 `card_state` ~ `is_leech` | `user_progress[].state` 객체 |
| `t_attempts`의 `stage_before`, `stage_after`, `is_retry`, `target_word_hit`, `study_date` | `attempts[].grade_detail` 객체 |
| `/api/meta`의 개수 | `counts.items` |

## 공통 규칙

- **콘텐츠 id 는 자동 증가가 아닙니다.** 생성기가 규칙대로 정해서 넣습니다 (아래 [id 규칙](#id-규칙)). `t_users.id`는 DB 가 붙이고, 세션과 답안의 id(uuid)는 클라이언트가 만듭니다.
- 짧은 문자열은 `varchar(255)`입니다 (JPA 기본 길이와 맞춤). 문장(해설 본문, 예문, 팁)은 길이 제한 없는 `text`입니다.
- 콘텐츠 테이블은 모든 컬럼이 `NOT NULL`입니다. 사용자 테이블에서 NULL 인 컬럼은 각 문서에 뜻을 적었습니다.
- 시각은 `timestamptz`(시간대 있음), 학습일은 `date`입니다. 학습일은 새벽 4시에 바뀌므로 시각에서 바로 계산하지 않고 따로 저장합니다.
- "정해진 값 중 하나" 컬럼 중 **단어장(`t_vocab_entries.part_of_speech`, `t_vocab_examples.type`)에만 CHECK 제약**이 있습니다 (D-009). 나머지 콘텐츠 `type`, `status`는 생성기가 보장합니다. 사용자 입력이 들어오는 테이블(V3)에는 CHECK 를 둡니다.
- 외래키는 삭제 동작을 지정하지 않았습니다(기본값 `NO ACTION`). 참조되는 행은 먼저 지울 수 없습니다. 콘텐츠는 지우지 않으므로 이대로 둡니다.
- 테이블·컬럼이 바뀌면(새 `V*.sql`) 해당 `tables/` 파일과, 그 테이블을 쓰는 `features/` 문서를 같이 고칩니다.
- **관계도 그림(`diagrams/*.svg`)은 손으로 고치지 않습니다.** `diagrams/build.py`의 `TABLES`(컬럼)·`DIAGRAMS`(배치)를 고치고 저장소 루트에서 `python docs/db/diagrams/build.py`를 실행하면 다시 만들어집니다 (Python 표준 라이브러리만 사용).

## id 규칙

| id | 규칙 | 예 |
|---|---|---|
| `t_vocab_entries.id` | 원본 순서(Part → 파일 순서)대로 1부터 | go = 1 |
| `t_vocab_examples.id` | `vocab_entry.id × 10 + 순번` (primary 1, fresh 2) | 단어 1번의 예문 = 11, 12 |
| `t_questions.id` | `vocab_entry.id × 10 + 형태 번호(1~9)` | 단어 1번의 문제 = 11~19 |
| `t_explanations.id` | `question.id`와 같음 | 11 |
| `t_collections.id` | `part_number`와 같음 | Part 3 = 3 |

id 가 원본 순서로 정해지므로, 원본에 단어를 추가할 때는 **맨 뒤에만** 추가합니다. 중간에 넣으면 뒤쪽 id 가 모두 밀립니다 ([content-pipeline.md](content-pipeline.md#콘텐츠를-바꾸는-법)).

## JSON 컬럼을 쓰는 이유

`prompt`, `answer_key`, `params`는 **행마다 모양이 다른 값**입니다. 예를 들어 선택형 문제의 `prompt`에는 `choices`가 있고, 빈칸 문제에는 `sentence`가 있습니다.
이런 값을 모두 컬럼으로 정규화하면 형태마다 테이블이 늘어나거나 대부분 비어 있는 컬럼이 생기므로 JSON 컬럼(`jsonb`)으로 둡니다.

JSON 컬럼은 아래 셋을 **모두** 만족할 때만 씁니다.
1. 행마다 모양이 다르다.
2. 항상 통째로 읽고 쓴다.
3. 안쪽 값으로 검색·정렬·집계·조인하지 않고, DB 제약도 필요 없다.

예전 `t_vocab_entries.note`는 1번을 만족하지 않아서 (900개 단어가 모두 같은 필드) 컬럼과 예문 테이블로 나눴습니다 ([D-009](../design/decisions.md)). JSON 안의 값에는 NOT NULL·CHECK·외래키 같은 DB 제약을 걸 수 없고, 모양이 맞는지는 생성기(`build-data.mjs`)와 앱 코드가 책임집니다.

## 직접 보기

```bash
docker compose exec db psql -U grindaday
```

```sql
\dt                 -- 테이블 목록
\d t_questions      -- 컬럼·인덱스·제약 보기
```
