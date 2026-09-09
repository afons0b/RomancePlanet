CREATE TABLE fireplace_messages (
    id UUID PRIMARY KEY,
    couple_id UUID NOT NULL REFERENCES couples (id),
    author_id UUID NOT NULL REFERENCES users (id),
    interaction_date DATE NOT NULL,
    content VARCHAR(280) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_fireplace_message_per_member_day UNIQUE (couple_id, author_id, interaction_date),
    CONSTRAINT ck_fireplace_messages_content CHECK (BTRIM(content) <> '')
);
