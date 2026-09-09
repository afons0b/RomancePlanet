CREATE INDEX idx_couple_invites_recipient_email_status
    ON couple_invites (recipient_email, status);

CREATE INDEX idx_fireplace_messages_couple_date
    ON fireplace_messages (couple_id, interaction_date);

CREATE INDEX idx_daily_quizzes_couple_date
    ON daily_quizzes (couple_id, quiz_date);

CREATE INDEX idx_love_transactions_couple_created_at
    ON love_transactions (couple_id, created_at DESC);

CREATE UNIQUE INDEX uq_active_couple_per_user
    ON couple_members (user_id)
    WHERE left_at IS NULL;

CREATE UNIQUE INDEX uq_pending_invite_sender_recipient
    ON couple_invites (sender_id, recipient_email)
    WHERE status = 'PENDING';
