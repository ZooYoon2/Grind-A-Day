-- V1: 콘텐츠(읽기 전용) 테이블 7개.
-- Flyway 규칙: 파일 이름 V<버전>__<설명>.sql. 한 번 적용된 파일은 절대 고치지 않는다
--   (Flyway 가 체크섬을 flyway_schema_history 에 저장해 두고, 바뀌면 기동을 막는다).
--   스키마를 바꾸려면 V2__xxx.sql 을 새로 추가한다.
-- 엔티티(ContentEntities.kt)와 모양이 같아야 한다. ddl-auto=validate 가 기동 시 비교한다.

CREATE TABLE items (
    id        bigint       PRIMARY KEY,
    item_type varchar(255) NOT NULL,
    title     varchar(255) NOT NULL,
    note      jsonb        NOT NULL
);

CREATE TABLE questions (
    id          bigint       PRIMARY KEY,
    format      varchar(255) NOT NULL,
    answer_type varchar(255) NOT NULL,
    prompt      jsonb        NOT NULL,
    answer_key  jsonb        NOT NULL,
    difficulty  integer      NOT NULL,
    status      varchar(255) NOT NULL,
    version     integer      NOT NULL
);

-- 문제 ↔ 단어 (N:M 연결). 복합 기본키 (question_id, item_id)
CREATE TABLE question_items (
    question_id bigint       NOT NULL REFERENCES questions (id),
    item_id     bigint       NOT NULL REFERENCES items (id),
    role        varchar(255) NOT NULL,
    PRIMARY KEY (question_id, item_id)
);
-- PK 인덱스는 (question_id, item_id) 순서라 question_id 로만 찾을 때 쓰인다.
-- "이 단어가 들어간 문제" 처럼 item_id 로 찾으려면 따로 인덱스가 필요하다.
CREATE INDEX idx_question_items_item_id ON question_items (item_id);

CREATE TABLE explanations (
    id          bigint       PRIMARY KEY,
    question_id bigint       NOT NULL REFERENCES questions (id),
    kind        varchar(255) NOT NULL,
    target      varchar(255),
    body        text         NOT NULL,
    reveal_when varchar(255) NOT NULL
);
CREATE INDEX idx_explanations_question_id ON explanations (question_id);

CREATE TABLE study_policies (
    id          bigint       PRIMARY KEY,
    name        varchar(255) NOT NULL,
    policy_type varchar(255) NOT NULL,
    params      jsonb        NOT NULL
);

CREATE TABLE collections (
    id     bigint       PRIMARY KEY,
    type   varchar(255) NOT NULL,
    day_no integer      NOT NULL,
    title  varchar(255) NOT NULL,
    topics jsonb        NOT NULL
);

CREATE TABLE collection_items (
    collection_id bigint  NOT NULL REFERENCES collections (id),
    item_id       bigint  NOT NULL REFERENCES items (id),
    position      integer NOT NULL,
    PRIMARY KEY (collection_id, item_id)
);
CREATE INDEX idx_collection_items_item_id ON collection_items (item_id);
