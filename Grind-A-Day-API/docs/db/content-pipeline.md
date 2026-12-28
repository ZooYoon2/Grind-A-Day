# 콘텐츠 파이프라인 — 단어 원본이 API 응답이 되기까지

학습 콘텐츠(단어·문제·해설)가 어디서 시작해서 어떤 단계를 거쳐 `GET /api/items` 같은 응답이 되는지 설명합니다.
처음 보는 용어는 [glossary.md](../design/glossary.md)에 있습니다.

## 한눈에 보기

```
 ① 원본 (사람이 고침)                ② 생성기 (Node)                     ③ 마이그레이션 파일 (git 에 커밋)
 content/vocab_raw.json  ──────▶  content/build-data.mjs  ──────▶  src/main/resources/db/migration/
 단어 900개, 한 줄 = 단어 1개        검증 → 변환 → SQL 생성                V2__seed_content.sql (약 3.5MB)
                                   node content/build-data.mjs
                                                                              │ ./gradlew build → jar 안에 포함
                                                                              ▼
 ⑥ 클라이언트                  ⑤ API 서버                                ④ DB
 웹·앱이 JSON 으로 받음  ◀────  ContentController  ◀── JPA ── PostgreSQL  ◀── Flyway (api 기동 시 1회 실행)
 GET /api/items ...            엔티티 → DTO → JSON                       t_vocab_entries ... 7개 테이블
```

| 단계 | 누가 / 언제 | 결과 |
|---|---|---|
| ① 원본 | 사람이 단어를 고칠 때 | `vocab_raw.json` |
| ② 생성기 | 사람이 `node content/build-data.mjs` 실행 | 검증 실패 시 멈춤. 통과하면 ③ 생성 |
| ③ 마이그레이션 파일 | git 에 커밋. Gradle 빌드 시 jar 에 들어감 | `V2__seed_content.sql` |
| ④ DB 적재 | **api 가 기동할 때 Flyway 가 자동 실행.** DB 에 아직 V2 기록이 없을 때 한 번만 | 7개 테이블에 행이 들어감 |
| ⑤ 조회 | 요청마다 | `ContentController`가 DB 를 읽어 DTO 로 응답 |

- 이전에는 ③이 JSON 8개(`seed/*.json`)였고, ④를 앱 코드(`ContentSeeder`)가 직접 했습니다. 왜 바꿨는지는 [decisions.md D-004](../design/decisions.md#d-004-콘텐츠-초기-데이터를-flyway-마이그레이션으로)를 보세요.
- ③을 git 에 커밋하므로 **서버를 빌드·실행할 때 Node 가 필요 없습니다.** Node 는 콘텐츠를 고칠 때만 씁니다.
- 생성기는 **결정적**입니다. 같은 원본으로 몇 번을 돌려도 같은 파일이 나옵니다. 보기 순서를 섞을 때도 단어 철자로 만든 고정 난수를 쓰고, 생성 시각 같은 값을 넣지 않습니다. 그래야 원본이 그대로면 파일도 바뀌지 않아 체크섬 문제가 생기지 않습니다.

## ① 원본: `vocab_raw.json`

JSON 배열이고, **원소 하나가 단어 하나**입니다.

```json
{"day": 1, "word": "go", "pos": "verb", "meaning_ko": "가다", "topic": "core_verbs", "category": "basic", "level": 1,
 "collocation": "go shopping", "collocation_ko": "쇼핑하러 가다",
 "example_en": "I usually go to the gym after work on weekdays.", "example_ko": "나는 평일에 보통 퇴근 후 헬스장에 간다.", "example_blank": "go",
 "fresh_en": "Last weekend I went to the beach with my friends.", "fresh_ko": "지난 주말에 친구들과 해변에 갔다.", "fresh_blank": "went",
 "distractors_ko": ["앉다", "먹다", "자다"], "distractors_en": ["eat", "sit", "buy"],
 "tip_ko": "과거형은 went, 과거분사는 gone으로 불규칙 변화한다."}
```

| 필드 | 뜻 | 어디로 가나 |
|---|---|---|
| `day` | Part 번호 (1~30). 날짜가 아님. 필드 이름만 예전 그대로 ([D-013](../design/decisions.md)) | `t_collections`(Part 묶음), `t_collection_vocab_entries`. 단어장 항목 id 순서도 결정 |
| `word` | 영어 단어 | `t_vocab_entries.lemma`, 한→영·듣기·철자 문제의 정답, 해설 |
| `pos` | 품사 (`verb`, `noun` …) | `t_vocab_entries.part_of_speech`, 문제 화면의 품사 표시 |
| `meaning_ko` | 한국어 뜻 | `t_vocab_entries.meaning_ko`, 영→한 문제의 정답, 한→영·철자 문제의 질문 |
| `topic` | 주제 (예: `core_verbs`) | `t_vocab_entries.topic`, `t_collections.topics`(Part마다 최대 3개) |
| `category`, `level` | 분류, 난이도 | **DB 에 넣지 않음** (모두 `basic`·`1`이었고 단어장 항목의 속성이 아님, D-009) |
| `collocation`, `collocation_ko` | 자주 같이 쓰는 표현과 뜻 | `t_vocab_entries`의 같은 이름 컬럼, "소리 내어 읽기" 문제 |
| `example_en`, `example_ko` | 기본 예문과 번역 | `t_vocab_examples` (`type`=`primary`), 빈칸 문제, 말하기 모범 문장 |
| `example_blank` | 기본 예문에서 빈칸으로 만들 말 (활용형 가능) | `t_vocab_examples.blank`, 빈칸 문제의 정답 |
| `fresh_en`, `fresh_ko`, `fresh_blank` | **처음 보는** 예문 (습득 시험용) | `t_vocab_examples` (`type`=`fresh`), 새 예문 빈칸 문제 |
| `distractors_ko` | 한국어 오답 보기 3개 | 영→한 선택 문제 |
| `distractors_en` | 영어 오답 보기 3개 | 한→영 선택, 듣고 고르기 문제 |
| `tip_ko` | 학습 팁 | `t_vocab_entries.tip_ko`, 해설 본문 |

## ② 생성기: `build-data.mjs`가 하는 일

### 1) 검증 — 하나라도 실패하면 아무 파일도 쓰지 않고 멈춤

- 필수 필드가 다 있는가, `pos`가 정해진 품사인가
- 같은 단어가 두 번 있지 않은가 (대소문자 무시)
- 예문이 6~16 단어인가, `*_blank`가 예문 안에 실제로 있는가
- 새 예문(`fresh_en`)이 기본 예문과 다른가
- 오답 보기가 정확히 3개이고, 서로 겹치지 않고, 정답이 섞여 있지 않은가
- 생성된 SQL 에 `${`가 없는가 (Flyway 플레이스홀더와 충돌 — [glossary.md](../design/glossary.md#데이터와-db))

### 2) 변환 — 단어 1개가 행 여러 개로 펼쳐짐

```
단어 1개 (go, Part 1, 원본에서 1번째)
 ├─ t_vocab_entries            1행   id = 1                  (Part 순 → 파일 순으로 1부터)
 ├─ t_collection_vocab_entries 1행   (collection 1, vocab_entry 1, position = 그 Part 안에서 순서)
 ├─ t_questions                9행   id = 11 ~ 19   (vocab_entry id × 10 + 형태 번호)
 ├─ t_question_vocab_entries   9행   문제 ↔ 단어 연결
 └─ t_explanations             7행   id = 문제 id   (채점하지 않는 말하기 2종은 해설 없음)

전체: t_vocab_entries 900, t_questions 8,100, t_question_vocab_entries 8,100, t_explanations 6,300
     t_collections 30 (Part 마다 1개), t_study_policies 1 (생성기 안의 POLICY 상수)
```

### 문제 형태 9종

| 번호 | `type` | `answer_type` | 무엇을 묻나 | 쓰는 원본 필드 | 나오는 SRS 단계 |
|:-:|---|---|---|---|:-:|
| 1 | `mc_en_ko` | choice | 영어 보고 한국어 뜻 고르기 | word, meaning_ko, distractors_ko | 0, 1 |
| 2 | `mc_ko_en` | choice | 한국어 뜻 보고 영어 고르기 | meaning_ko, word, distractors_en | 0 |
| 3 | `listen_pick` | choice | 발음 듣고 단어 고르기 | word, distractors_en | 1 |
| 4 | `spell_hint` | exact_text | 뜻 보고 철자 쓰기 (첫 글자 힌트) | meaning_ko, word | 2 |
| 5 | `cloze_typed` | exact_text | 기본 예문 빈칸 채우기 | example_* | 3 |
| 6 | `spell_nohint` | exact_text | 뜻 보고 철자 쓰기 (힌트 없음) | meaning_ko, word | 4 |
| 7 | `cloze_fresh` | exact_text | 처음 보는 예문 빈칸 채우기 | fresh_* | 5, 6 |
| 8 | `speak_read` | ungraded | 연어 소리 내어 읽기 | collocation | 4 |
| 9 | `speak_sentence` | ungraded | 단어로 내 문장 말하기 | word, example_en | 5 |

- 선택형 보기 순서는 단어 철자로 만든 고정 난수로 섞습니다. 그래서 실행할 때마다 같습니다.
- 단계별 간격과 시험 형태는 생성기 안의 `POLICY` 상수입니다. 웹 테스트용 사본이 `Grind-A-Day-Web/scripts/fixtures/study_policies.json`에 있습니다.

### 3) SQL 생성

- 테이블마다 `INSERT INTO ... VALUES (...), (...);`를 500행씩 끊어 씁니다.
- 순서는 외래키 순서입니다. 참조당하는 테이블(`t_vocab_entries`, `t_questions`)을 먼저, 그것을 가리키는 예문· 연결 테이블을 나중에 씁니다.
- JSON 값(`prompt`, `answer_key` …)은 `'{...}'::jsonb` 리터럴로 씁니다. 문자열 안의 `'`는 `''`로 바꿉니다.
- 예전에는 `ON CONFLICT DO NOTHING`(같은 기본키가 있으면 건너뜀)을 붙여, 예전 방식(`ContentSeeder`)으로 데이터가 들어 있던 DB 에도 V2 가 적용되게 했습니다. 2026-12-05 개발 DB 를 리셋하면서([D-008](../design/decisions.md)) 그런 DB 가 없어져 뺐습니다. 이제 같은 기본키가 있으면 V2 가 실패합니다 (= 잘못된 상태를 바로 알 수 있음).

## ④ DB 적재: Flyway

api 가 뜰 때 Spring Boot 가 Flyway 를 먼저 실행합니다. 웹 요청을 받기 전입니다.

1. `flyway_schema_history` 테이블을 보고 "이 DB 에 어떤 버전까지 적용됐나"를 확인합니다.
2. 적용되지 않은 `V*.sql`을 버전 순서대로 실행합니다. 빈 DB 라면 V1(테이블) → V2(데이터) → V3(사용자 테이블) → V4(Day → Part)입니다.
3. 실행한 파일마다 버전, 이름, **체크섬**(파일 내용으로 계산한 값)을 기록합니다.
4. 다음 기동부터는 V1·V2 를 건너뜁니다. 대신 체크섬을 다시 계산해서 기록과 다르면 **기동을 멈춥니다.** 이미 적용된 파일이 몰래 바뀌는 것을 막는 장치입니다.

- api 가 여러 대 동시에 떠도 안전합니다. Flyway 가 DB 잠금(advisory lock)을 잡으므로 한 대만 실행하고 나머지는 기다렸다가 "이미 적용됨"으로 넘어갑니다.
- V2 는 `Day 1`, `day_number`로 넣고 V4 가 `Part 1`, `part_number`로 바꿉니다. 적용된 V2 를 고칠 수 없어서 옛 이름이 파일에 남아 있습니다.
- V2 는 한 트랜잭션입니다. 중간에 실패하면 전부 취소되고, 기록도 남지 않습니다.

## 콘텐츠를 바꾸는 법

핵심 규칙은 **"한 번 어떤 DB 에든 적용된 마이그레이션 파일은 고치지 않는다"**입니다. 생성기도 V2 내용이 바뀌려 하면 멈추고 아래 안내를 출력합니다.

| 상황 | 방법 |
|---|---|
| **A. 아직 운영 DB 가 없다** (개발 DB 만 있고, 지워도 됨) | 원본 수정 → `node content/build-data.mjs --force` → `docker compose down -v && docker compose up -d` → `./gradlew bootRun` |
| **B. 운영 DB 에 V2 가 적용됐고, 단어를 추가한다** | V2 는 그대로 둡니다. 원본 **맨 뒤에** 단어를 추가하고, 새 행만 넣는 `V5__add_words_xxx.sql`을 만듭니다 |
| **C. 운영 DB 의 기존 단어를 고친다** (오타 등) | 새 마이그레이션에 `UPDATE t_vocab_entries SET meaning_ko = ... WHERE id = ...;`처럼 바꿀 행만 씁니다 |

- B·C 용 SQL 을 자동으로 만들어 주는 기능은 아직 생성기에 없습니다. 운영 DB 가 생겨 필요해지면 추가합니다 ([roadmap.md](../roadmap.md) 5단계). 지금은 개발 DB 만 있으므로 A 로 충분합니다.
- 단어를 **중간에 끼워 넣거나 지우면 안 됩니다.** 단어장 항목 id 가 원본 순서로 매겨지므로 순서가 바뀌면 id 가 밀리고, 학습 기록이 다른 단어를 가리키게 됩니다.
- 실수로 적용된 파일을 고쳐 기동이 막혔다면: 개발 DB 는 `docker compose down -v`로 비웁니다. 운영 DB 라면 파일을 원래대로 되돌리는 것이 먼저입니다.

### 왜 "반복 마이그레이션(`R__`)"을 쓰지 않았나

Flyway 에는 파일이 바뀔 때마다 다시 실행되는 `R__*.sql`도 있습니다. 콘텐츠를 고치면 자동으로 반영되니 편해 보입니다.
하지만 다시 실행될 때마다 전체 데이터를 덮어쓰게 됩니다. 그러면 "처음에 기본값을 넣고, 그 뒤로는 운영 중에 DB 에서 관리한다"는 방향과 맞지 않습니다. 운영 중에 DB 에서 고친 값이 다음 배포 때 원본으로 되돌아갈 수 있기 때문입니다.
그래서 초기 데이터는 한 번만 실행되는 `V2`로 두고, 이후 변경은 새 버전 파일로 쌓습니다.

## 확인하는 법

```bash
# 생성기만 돌려 보기 (내용이 그대로면 "OK ..." 만 나오고 파일은 바뀌지 않음)
node content/build-data.mjs

# 테스트: 빈 PostgreSQL 컨테이너에 V1·V2 를 적용하고 API 응답 확인 (ContentMigrationTest)
./gradlew test

# 개발 DB 에서 직접 보기
docker compose exec db psql -U grindaday
  select version, description, checksum, success from flyway_schema_history;
  select count(*) from t_questions;                               -- 8100
  select id, lemma, part_of_speech, meaning_ko from t_vocab_entries order by id limit 5;

curl -s http://localhost:8080/api/meta                            # {"counts":{"items":900, ...}}
```
