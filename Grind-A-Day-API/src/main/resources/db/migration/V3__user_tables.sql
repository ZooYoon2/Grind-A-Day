-- V3: 사용자와 학습 기록 테이블. 지금까지 브라우저 localStorage 에 있던 것을 옮겨 온다. (D-011)
-- 콘텐츠 테이블(V1)과 달리 앱이 계속 쓰는 테이블이라, 잘못된 값이 못 들어오게 CHECK·FK 를 촘촘히 건다.
-- 엔티티: study/StudyEntities.kt, user/UserEntities.kt (ddl-auto=validate 가 기동 때 비교)

-- 사용자. 로그인 정보(구글 계정, 비밀번호 등)는 여기 넣지 않는다. 방식이 정해지면 이 표를 가리키는 표를 따로 만든다 (D-011)
-- GENERATED ALWAYS AS IDENTITY: id 를 DB 가 1, 2, 3 … 으로 붙인다. 콘텐츠 id 는 생성기가 정하지만 사용자는 가입 순서라 미리 알 수 없다
CREATE TABLE t_users (
    id           bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    display_name varchar(255) NOT NULL,   -- 화면에 보여 줄 이름
    created_at   timestamptz  NOT NULL
);

-- 로그인이 생기기 전까지 모든 기록의 주인이 되는 사용자 (id = 1, application.properties 의 app.user.default-id)
INSERT INTO t_users (display_name, created_at) VALUES ('기본 사용자', now());

-- 사용자 설정 (사용자와 1:1). user_id 가 기본키이자 외래키라서 한 사람에 한 행만 있을 수 있다
CREATE TABLE t_user_settings (
    user_id              bigint           PRIMARY KEY REFERENCES t_users (id),
    timezone             varchar(255)     NOT NULL,
    day_start_hour       integer          NOT NULL,   -- 이 시각 전은 전날 학습으로 친다
    daily_new_limit      integer          NOT NULL,
    review_cap           integer          NOT NULL,   -- 하루 복습 단어 상한
    backlog_stop         integer          NOT NULL,   -- 밀린 복습이 이 이상이면 새 단어 중단
    no_new_weekday       integer,                     -- 새 단어를 쉬는 요일 (0=일). NULL = 없음
    leech_threshold      integer          NOT NULL,
    leech_daily_cap      integer          NOT NULL,
    tts_rate             double precision NOT NULL,
    auto_advance_correct boolean          NOT NULL,
    CONSTRAINT ck_user_settings_day_start_hour CHECK (day_start_hour BETWEEN 0 AND 23),
    CONSTRAINT ck_user_settings_no_new_weekday CHECK (no_new_weekday BETWEEN 0 AND 6)
);

-- 단어별 진도: 사용자 × 단어 하나에 한 행
CREATE TABLE t_user_progress (
    user_id          bigint       NOT NULL REFERENCES t_users (id),
    vocab_entry_id   bigint       NOT NULL REFERENCES t_vocab_entries (id),
    policy_id        bigint       NOT NULL REFERENCES t_study_policies (id),
    status           varchar(255) NOT NULL,   -- active: 복습 중 / done: 장기 기억 / suspended: 쉼
    due_date         date,                    -- 다음 복습일 (학습일). done 이면 NULL
    card_state       varchar(255) NOT NULL,
    stage            integer      NOT NULL,   -- SRS 단계 0~6
    introduced_on    date         NOT NULL,   -- 처음 배운 학습일
    last_reviewed_at timestamptz,
    graduated_on     date,
    mastered_on      date,
    review_count     integer      NOT NULL,
    lapse_count      integer      NOT NULL,   -- 1단계 이상에서 틀린 횟수
    is_leech         boolean      NOT NULL,   -- 난적: 자꾸 틀리는 단어
    PRIMARY KEY (user_id, vocab_entry_id),
    CONSTRAINT ck_user_progress_status CHECK (status IN ('active', 'done', 'suspended')),
    CONSTRAINT ck_user_progress_card_state CHECK (card_state IN ('learning', 'review', 'graduated', 'mastered', 'suspended')),
    CONSTRAINT ck_user_progress_stage CHECK (stage BETWEEN 0 AND 6)
);

-- 학습 세션: "학습 시작"을 누른 때부터 끝낼 때까지
-- id 가 uuid 인 이유: 클라이언트가 만들어 보낸다. 응답을 못 받아 같은 요청을 다시 보내도 같은 id 라 두 번 저장되지 않는다
CREATE TABLE t_study_sessions (
    id           uuid        PRIMARY KEY,
    user_id      bigint      NOT NULL REFERENCES t_users (id),
    study_date   date        NOT NULL,
    started_at   timestamptz NOT NULL,
    ended_at     timestamptz,               -- 창을 그냥 닫으면 NULL 로 남는다
    new_count    integer     NOT NULL,
    review_count integer     NOT NULL,
    CONSTRAINT uq_study_sessions_id_user_id UNIQUE (id, user_id)   -- 아래 t_attempts 의 복합 외래키가 가리키려면 필요
);
CREATE INDEX idx_study_sessions_user_id_started_at ON t_study_sessions (user_id, started_at);

-- 푼 답안: 답 1번 = 1행. 한 번 쌓이면 고치지 않는다
CREATE TABLE t_attempts (
    id              uuid             PRIMARY KEY,
    user_id         bigint           NOT NULL REFERENCES t_users (id),
    question_id     bigint           NOT NULL REFERENCES t_questions (id),
    session_id      uuid,                       -- 옛 백업에 세션이 없는 답안은 NULL
    outcome         varchar(255)     NOT NULL,
    score           double precision,           -- 1 / 0.5 / 0. 채점하지 않는 문제는 NULL
    response        jsonb            NOT NULL,  -- 사용자가 낸 답. 문제 형태마다 모양이 다르다: {"choice":"A"} / {"text":"go"} / {"transcript":"…"}
    response_ms     integer          NOT NULL,
    stage_before    integer          NOT NULL,
    stage_after     integer,                    -- 이 답으로 단계 판정이 끝났을 때만 값이 있다
    is_retry        boolean          NOT NULL,
    target_word_hit boolean,                    -- 말하기 문제에서 목표 단어가 들렸나
    study_date      date             NOT NULL,
    created_at      timestamptz      NOT NULL,
    -- 복합 외래키: 세션의 주인과 답안의 주인이 같아야 한다. 남의 세션 id 로는 저장할 수 없다
    CONSTRAINT fk_attempts_session FOREIGN KEY (session_id, user_id) REFERENCES t_study_sessions (id, user_id),
    CONSTRAINT ck_attempts_outcome CHECK (outcome IN ('correct', 'slow_correct', 'near_miss', 'wrong', 'ungraded'))
);
CREATE INDEX idx_attempts_user_id_created_at ON t_attempts (user_id, created_at);
CREATE INDEX idx_attempts_session_id ON t_attempts (session_id);
