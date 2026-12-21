package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.DocumentChunk;
import com.swapnil.portfolioai.repository.DocumentRepository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class VectorStorageService {

    private final JdbcTemplate jdbcTemplate;
    private final DocumentRepository documentRepository;

    private static final int VECTOR_DIMENSIONS = 768;
    private static final int BATCH_SIZE = 100;

    public VectorStorageService(
            JdbcTemplate jdbcTemplate,
            DocumentRepository documentRepository) {

        this.jdbcTemplate = jdbcTemplate;
        this.documentRepository = documentRepository;
    }

    @Transactional
    public UUID storeDocument(
            String source,
            String fileName,
            String fileType,
            String fileHash,
            List<DocumentChunk> chunks,
            List<float[]> embeddings,
            String embeddingModel) {

        Assert.hasText(source, "Source is required");
        Assert.hasText(fileName, "File name is required");
        Assert.hasText(fileType, "File type is required");
        Assert.hasText(fileHash, "File hash is required");
        Assert.hasText(embeddingModel, "Embedding model is required");

        Assert.notEmpty(chunks, "Chunks cannot be empty");
        Assert.notEmpty(embeddings, "Embeddings cannot be empty");

        Assert.isTrue(
                chunks.size() == embeddings.size(),
                "Chunks and embeddings count must match"
        );

        // Validate all inputs before modifying the database
        for (int i = 0; i < chunks.size(); i++) {

            DocumentChunk chunk = chunks.get(i);

            Assert.notNull(chunk, "Chunk cannot be null");

            Assert.isTrue(
                    source.equals(chunk.source()),
                    "Chunk source does not match document source"
            );

            Assert.isTrue(
                    chunk.chunkIndex() == i,
                    "Invalid chunk sequence"
            );

            Assert.hasText(chunk.content(), "Chunk cannot be blank");

            validateVector(embeddings.get(i));
        }

        // Insert or update the original document
        UUID documentId = documentRepository.upsertDocument(
                source,
                fileName,
                fileType,
                fileHash
        );

        // Remove previous chunks when reindexing
        jdbcTemplate.update(
                "DELETE FROM document_chunks WHERE document_id = ?",
                documentId
        );

        String sql = """
                INSERT INTO document_chunks
                    (document_id, chunk_index, content,
                     embedding, embedding_model)
                VALUES (?, ?, ?, CAST(? AS vector), ?)
                """;

        // Batch insert all chunks and embeddings
        jdbcTemplate.batchUpdate(
                sql,
                chunks,
                BATCH_SIZE,
                (ps, chunk) -> {

                    float[] vector =
                            embeddings.get(chunk.chunkIndex());

                    ps.setObject(1, documentId);
                    ps.setInt(2, chunk.chunkIndex());
                    ps.setString(3, chunk.content());
                    ps.setString(4, Arrays.toString(vector));
                    ps.setString(5, embeddingModel);
                }
        );

        return documentId;
    }

    // Only the dedicated resume instance may invalidate its own chat sessions.
    @Transactional
    public UUID replaceResume(String hash, List<DocumentChunk> chunks,
            List<float[]> vectors, String model) {
        Boolean isolated = jdbcTemplate.queryForObject("""
                SELECT current_database() = 'resume_ai'
                   AND NOT EXISTS (SELECT 1 FROM documents WHERE source <> 'profile.md')
                """, Boolean.class);
        if (!Boolean.TRUE.equals(isolated)) {
            throw new IllegalStateException("Expected a dedicated resume database");
        }
        UUID id = storeDocument("profile.md", "profile.md", "md", hash, chunks, vectors, model);
        // Expire previous sessions without deleting messages. V2 requires expiry after creation.
        jdbcTemplate.update("""
                UPDATE conversations
                SET expires_at = GREATEST(clock_timestamp(), created_at + interval '1 microsecond')
                WHERE expires_at > clock_timestamp()
                """);
        return id;
    }

    private void validateVector(float[] vector) {

        if (vector == null || vector.length != VECTOR_DIMENSIONS) {
            throw new IllegalArgumentException(
                    "Expected a 768-dimensional embedding"
            );
        }

        boolean nonZero = false;

        for (float value : vector) {

            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(
                        "Embedding contains invalid values"
                );
            }

            if (value != 0.0f) {
                nonZero = true;
            }
        }

        if (!nonZero) {
            throw new IllegalArgumentException(
                    "Zero vectors cannot be used for cosine similarity"
            );
        }
    }
}
