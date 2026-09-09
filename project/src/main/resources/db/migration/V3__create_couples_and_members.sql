CREATE TABLE couples (
    id UUID PRIMARY KEY,
    status VARCHAR(20) NOT NULL,
    timezone VARCHAR(50) NOT NULL,
    created_from_invite_id UUID NOT NULL UNIQUE REFERENCES couple_invites (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at TIMESTAMPTZ,
    CONSTRAINT ck_couples_status CHECK (status IN ('ACTIVE', 'ENDED')),
    CONSTRAINT ck_couples_ended_at CHECK (
        (status = 'ACTIVE' AND ended_at IS NULL)
        OR (status = 'ENDED' AND ended_at IS NOT NULL)
    )
);

CREATE TABLE couple_members (
    id UUID PRIMARY KEY,
    couple_id UUID NOT NULL REFERENCES couples (id),
    user_id UUID NOT NULL REFERENCES users (id),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    left_at TIMESTAMPTZ,
    CONSTRAINT uq_couple_members_couple_user UNIQUE (couple_id, user_id),
    CONSTRAINT ck_couple_members_dates CHECK (left_at IS NULL OR left_at >= joined_at)
);
