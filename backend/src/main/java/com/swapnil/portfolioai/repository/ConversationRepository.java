package com.swapnil.portfolioai.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.Assert;

import java.util.UUID;

@Repository
public class ConversationRepository {

    private final JdbcTemplate jdbcTemplate;

    public ConversationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public UUID createConversation(
            String ownerTokenHash,
            int expiryHours) {

        validateHash(ownerTokenHash);

        Assert.isTrue(expiryHours > 0,
                "Expiry hours must be positive");

        String sql = """
                INSERT INTO conversations (
                    owner_token_hash,
                    expires_at
                )
                VALUES (
                    ?,
                    CURRENT_TIMESTAMP + (? * INTERVAL '1 hour')
                )
                RETURNING id
                """;

        return jdbcTemplate.queryForObject(
                sql,
                UUID.class,
                ownerTokenHash,
                expiryHours
        );
    }

    public boolean isActiveConversation(
            UUID conversationId,
            String ownerTokenHash) {

        Assert.notNull(conversationId,
                "Conversation ID is required");

        validateHash(ownerTokenHash);

        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM conversations
                    WHERE id = ?
                    AND owner_token_hash = ?
                    AND expires_at > CURRENT_TIMESTAMP
                )
                """;

        return Boolean.TRUE.equals(
                jdbcTemplate.queryForObject(
                        sql,
                        Boolean.class,
                        conversationId,
                        ownerTokenHash
                )
        );
    }

    public boolean deleteConversation(
            UUID conversationId,
            String ownerTokenHash) {

        Assert.notNull(conversationId,
                "Conversation ID is required");

        validateHash(ownerTokenHash);

        String sql = """
                DELETE FROM conversations
                WHERE id = ?
                AND owner_token_hash = ?
                """;

        return jdbcTemplate.update(
                sql,
                conversationId,
                ownerTokenHash
        ) == 1;
    }

    private void validateHash(String hash) {

        Assert.isTrue(
                hash != null && hash.matches("[0-9a-f]{64}"),
                "Invalid owner token hash"
        );
    }
}
