CREATE TABLE love_transactions (
    id UUID PRIMARY KEY,
    couple_id UUID NOT NULL REFERENCES couples (id),
    actor_user_id UUID REFERENCES users (id),
    type VARCHAR(40) NOT NULL,
    points INTEGER NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    source_id UUID NOT NULL,
    interaction_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_love_transactions_source UNIQUE (source_type, source_id),
    CONSTRAINT ck_love_transactions_type CHECK (type IN ('FIREPLACE_MESSAGE', 'QUIZ_MATCH', 'QUIZ_DIFFERENT')),
    CONSTRAINT ck_love_transactions_source_type CHECK (source_type IN ('FIREPLACE_MESSAGE', 'DAILY_QUIZ')),
    CONSTRAINT ck_love_transactions_points CHECK (points > 0),
    CONSTRAINT ck_love_transactions_type_source CHECK (
        (type = 'FIREPLACE_MESSAGE' AND source_type = 'FIREPLACE_MESSAGE' AND points = 5)
        OR (type = 'QUIZ_MATCH' AND source_type = 'DAILY_QUIZ' AND points = 15)
        OR (type = 'QUIZ_DIFFERENT' AND source_type = 'DAILY_QUIZ' AND points = 5)
    )
);
