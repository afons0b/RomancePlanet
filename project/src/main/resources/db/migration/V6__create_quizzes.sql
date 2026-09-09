CREATE TABLE quiz_questions (
    id UUID PRIMARY KEY,
    text VARCHAR(500) NOT NULL,
    answer_type VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_quiz_questions_text CHECK (BTRIM(text) <> ''),
    CONSTRAINT ck_quiz_questions_answer_type CHECK (answer_type IN ('TEXT'))
);

CREATE TABLE daily_quizzes (
    id UUID PRIMARY KEY,
    couple_id UUID NOT NULL REFERENCES couples (id),
    question_id UUID NOT NULL REFERENCES quiz_questions (id),
    quiz_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    result VARCHAR(20),
    awarded_points INTEGER,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_daily_quizzes_couple_date UNIQUE (couple_id, quiz_date),
    CONSTRAINT ck_daily_quizzes_status CHECK (status IN ('OPEN', 'COMPLETED', 'EXPIRED')),
    CONSTRAINT ck_daily_quizzes_result CHECK (result IS NULL OR result IN ('MATCH', 'DIFFERENT')),
    CONSTRAINT ck_daily_quizzes_completion CHECK (
        (status = 'COMPLETED'
            AND result IS NOT NULL
            AND completed_at IS NOT NULL
            AND ((result = 'MATCH' AND awarded_points = 15)
                OR (result = 'DIFFERENT' AND awarded_points = 5)))
        OR (status <> 'COMPLETED'
            AND result IS NULL
            AND awarded_points IS NULL
            AND completed_at IS NULL)
    )
);

CREATE TABLE quiz_answers (
    id UUID PRIMARY KEY,
    daily_quiz_id UUID NOT NULL REFERENCES daily_quizzes (id),
    user_id UUID NOT NULL REFERENCES users (id),
    answer_text VARCHAR(500) NOT NULL,
    normalized_answer VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_quiz_answers_quiz_user UNIQUE (daily_quiz_id, user_id),
    CONSTRAINT ck_quiz_answers_text CHECK (BTRIM(answer_text) <> ''),
    CONSTRAINT ck_quiz_answers_normalized CHECK (BTRIM(normalized_answer) <> '')
);
