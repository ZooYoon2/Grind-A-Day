-- V1: 콘텐츠(읽기 전용) 테이블 8개. 사람이 직접 쓰는 파일이다.
-- 데이터는 V2__seed_content.sql (content/build-data.mjs 가 생성) 이 넣는다.
--
-- Flyway 규칙: 파일 이름 V<버전>__<설명>.sql. Flyway 는 적용한 버전과 체크섬을 DB 의 flyway_schema_history 에
--   기록하고, 다음 기동 때 "아직 적용 안 된 버전"만 실행한다. 한 번 적용된 파일을 고치면 체크섬이 달라져 기동이 막힌다.
--   → 스키마를 바꾸려면 새 버전 파일(V3__xxx.sql)을 추가한다.
--   (개발 단계 리셋: 사용자 데이터가 없어 V1·V2 를 다시 썼다.
--    2026-12-05 이름 정리 D-008, 2026-12-06 단어장 note 정규화 D-009. 이후 변경은 V3 부터 마이그레이션으로)
--
-- 이름 규칙: 소문자 snake_case, 테이블은 t_ + 복수형, 연결 테이블은 t_<A>_<B>, 외래키 컬럼은 <대상 단수>_id,
--   분류 컬럼은 type, 범용 단어(examples …)는 소속을 앞에 붙인다(t_vocab_examples). 제약 이름 uq_/ck_/idx_.
--   (docs/db/README.md "이름 규칙")
-- 엔티티(ContentEntities.kt)와 모양이 같아야 한다. ddl-auto=validate 가 기동 시 비교한다.

-- 단어장 항목: 학습할 영어 표제어 하나 (go, get up …). 단어마다 하나뿐인 값은 모두 컬럼이다.
CREATE TABLE t_vocab_entries (
    id             bigint       PRIMARY KEY,
    lemma          varchar(255) NOT NULL,   -- 표제어 (사전 대표형: 동사는 원형, 명사는 단수)
    part_of_speech varchar(255) NOT NULL,   -- 품사
    meaning_ko     varchar(255) NOT NULL,   -- 한국어 뜻. 뜻이 여럿이면 쉼표로 묶여 있다 (뜻 테이블로 나누는 건 2단계)
    collocation    varchar(255) NOT NULL,   -- 자주 같이 쓰는 표현 (go shopping)
    collocation_ko varchar(255) NOT NULL,
    topic          varchar(255) NOT NULL,   -- 주제 (core_verbs …)
    tip_ko         text         NOT NULL,   -- 학습 팁
    -- 같은 철자라도 품사가 다르면 다른 항목이다 (light 명사 / light 형용사). 같은 (철자, 품사)는 두 번 못 넣는다
    CONSTRAINT uq_vocab_entries_lemma_part_of_speech UNIQUE (lemma, part_of_speech),
    -- CHECK: 행을 넣거나 고칠 때마다 이 조건을 검사하고, 거짓이면 거절한다. 오타 품사('verbb')가 DB 에 들어올 수 없다
    CONSTRAINT ck_vocab_entries_part_of_speech CHECK (part_of_speech IN (
        'verb', 'noun', 'adjective', 'adverb', 'preposition', 'conjunction',
        'phrasal verb', 'pronoun', 'determiner', 'interjection'))
);

-- 단어장 예문: 단어 하나에 여러 개 (1:N 자식 테이블). 지금은 단어마다 primary 1개 + fresh 1개
CREATE TABLE t_vocab_examples (
    id             bigint       PRIMARY KEY,
    vocab_entry_id bigint       NOT NULL REFERENCES t_vocab_entries (id),
    type           varchar(255) NOT NULL,   -- primary: 학습용 / fresh: 습득 시험(cloze_fresh)용 처음 보는 문장
    sentence       text         NOT NULL,   -- 영어 문장
    sentence_ko    text         NOT NULL,   -- 번역
    blank          varchar(255) NOT NULL,   -- 빈칸으로 뚫을 실제 형태. 변형된 꼴일 수 있다 (go 의 예문에서 went)
    -- 단어 하나에 같은 종류 예문은 하나. 예문을 늘리게 되면 이 제약을 풀고 순서 컬럼을 둔다
    CONSTRAINT uq_vocab_examples_vocab_entry_id_type UNIQUE (vocab_entry_id, type),
    CONSTRAINT ck_vocab_examples_type CHECK (type IN ('primary', 'fresh'))
);
-- vocab_entry_id 인덱스는 따로 만들지 않는다: UNIQUE 제약이 (vocab_entry_id, type) 인덱스를 만들고,
-- 복합 인덱스는 앞 컬럼(vocab_entry_id)만으로 찾을 때도 쓰인다.

CREATE TABLE t_questions (
    id          bigint       PRIMARY KEY,
    type        varchar(255) NOT NULL,   -- 출제 형태: mc_en_ko, cloze_typed …
    answer_type varchar(255) NOT NULL,   -- 채점 방식: choice, exact_text, ungraded
    prompt      jsonb        NOT NULL,   -- 문제 내용. 형태마다 모양이 다르다
    answer_key  jsonb        NOT NULL,   -- 정답표
    difficulty  integer      NOT NULL,
    status      varchar(255) NOT NULL,
    version     integer      NOT NULL
);

-- 문제 ↔ 단어장 항목 (N:M 연결). 복합 기본키 (question_id, vocab_entry_id)
CREATE TABLE t_question_vocab_entries (
    question_id    bigint NOT NULL REFERENCES t_questions (id),
    vocab_entry_id bigint NOT NULL REFERENCES t_vocab_entries (id),
    PRIMARY KEY (question_id, vocab_entry_id)
);
-- PK 인덱스는 (question_id, vocab_entry_id) 순서라 question_id 로만 찾을 때 쓰인다.
-- "이 단어가 들어간 문제" 처럼 vocab_entry_id 로 찾으려면 따로 인덱스가 필요하다.
CREATE INDEX idx_question_vocab_entries_vocab_entry_id ON t_question_vocab_entries (vocab_entry_id);

CREATE TABLE t_explanations (
    id          bigint       PRIMARY KEY,
    question_id bigint       NOT NULL REFERENCES t_questions (id),
    type        varchar(255) NOT NULL,   -- summary
    body        text         NOT NULL
);
CREATE INDEX idx_explanations_question_id ON t_explanations (question_id);

CREATE TABLE t_study_policies (
    id     bigint       PRIMARY KEY,
    name   varchar(255) NOT NULL,
    type   varchar(255) NOT NULL,   -- srs_stage
    params jsonb        NOT NULL
);

CREATE TABLE t_collections (
    id         bigint       PRIMARY KEY,
    type       varchar(255) NOT NULL,   -- day_pack
    day_number integer      NOT NULL,
    title      varchar(255) NOT NULL,
    topics     jsonb        NOT NULL
);

CREATE TABLE t_collection_vocab_entries (
    collection_id  bigint  NOT NULL REFERENCES t_collections (id),
    vocab_entry_id bigint  NOT NULL REFERENCES t_vocab_entries (id),
    position       integer NOT NULL,
    PRIMARY KEY (collection_id, vocab_entry_id)
);
CREATE INDEX idx_collection_vocab_entries_vocab_entry_id ON t_collection_vocab_entries (vocab_entry_id);
