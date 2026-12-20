CREATE TABLE conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    owner_token_hash VARCHAR(64) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    expires_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT chk_owner_token_hash
        CHECK (owner_token_hash ~ '^[0-9a-f]{64}$'),

    CONSTRAINT chk_conversation_expiry
        CHECK (expires_at > created_at)
);

CREATE TABLE conversation_messages (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    conversation_id UUID NOT NULL,

    role VARCHAR(20) NOT NULL,

    content TEXT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_messages_conversation
        FOREIGN KEY (conversation_id)
        REFERENCES conversations(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_message_role
        CHECK (role IN ('USER', 'ASSISTANT')),

    CONSTRAINT chk_message_content
        CHECK (btrim(content) <> '')
);

CREATE INDEX idx_conversations_expiry
    ON conversations(expires_at);

CREATE INDEX idx_conversation_messages_history
    ON conversation_messages(conversation_id, id DESC);
