CREATE TABLE couple_invites (
    id UUID PRIMARY KEY,
    sender_id UUID NOT NULL REFERENCES users (id),
    recipient_id UUID REFERENCES users (id),
    recipient_email VARCHAR(254) NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_couple_invites_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_couple_invites_email_normalized CHECK (recipient_email = LOWER(recipient_email)),
    CONSTRAINT ck_couple_invites_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT ck_couple_invites_accepted_at CHECK (
        (status = 'ACCEPTED' AND accepted_at IS NOT NULL)
        OR (status <> 'ACCEPTED' AND accepted_at IS NULL)
    )
);
