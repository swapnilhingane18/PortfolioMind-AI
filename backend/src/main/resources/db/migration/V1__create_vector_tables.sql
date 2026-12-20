-- Enable vector support
CREATE EXTENSION IF NOT EXISTS vector;

-- Store original document information
CREATE TABLE documents (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    source TEXT NOT NULL UNIQUE,

    file_name TEXT NOT NULL,

    file_type VARCHAR(20) NOT NULL,

    file_hash VARCHAR(64) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_document_source
        CHECK (btrim(source) <> ''),

    CONSTRAINT chk_document_hash
        CHECK (file_hash ~ '^[0-9a-f]{64}$')
);

-- Store document chunks and their embeddings
CREATE TABLE document_chunks (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    document_id UUID NOT NULL,

    chunk_index INTEGER NOT NULL,

    content TEXT NOT NULL,

    embedding VECTOR(768) NOT NULL,

    embedding_model TEXT NOT NULL,

    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_document_chunks_document
        FOREIGN KEY (document_id)
        REFERENCES documents(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_document_chunk
        UNIQUE (document_id, chunk_index),

    CONSTRAINT chk_chunk_index
        CHECK (chunk_index >= 0),

    CONSTRAINT chk_chunk_content
        CHECK (btrim(content) <> ''),

    CONSTRAINT chk_embedding_model
        CHECK (btrim(embedding_model) <> ''),

    CONSTRAINT chk_metadata_object
        CHECK (jsonb_typeof(metadata) = 'object')
);