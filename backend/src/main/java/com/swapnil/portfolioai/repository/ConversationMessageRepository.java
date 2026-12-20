package com.swapnil.portfolioai.repository;

import com.swapnil.portfolioai.dto.ConversationMessage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class ConversationMessageRepository {

    private final JdbcTemplate jdbcTemplate;

    public ConversationMessageRepository(
            JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public boolean saveExchange(
            UUID conversationId,
            String ownerTokenHash,
            String question,
            String answer) {

        validateAccess(conversationId, ownerTokenHash);

        Assert.hasText(question, "Question cannot be blank");
        Assert.hasText(answer, "Answer cannot be blank");

        String updateSql = """
                UPDATE conversations
                SET updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                AND owner_token_hash = ?
                AND expires_at > CURRENT_TIMESTAMP
                """;

        int updated = jdbcTemplate.update(
                updateSql,
                conversationId,
                ownerTokenHash
        );

        if (updated == 0) {
            return false;
        }

        String insertSql = """
                INSERT INTO conversation_messages (
                    conversation_id,
                    role,
                    content
                )
                VALUES
                    (?, 'USER', ?),
                    (?, 'ASSISTANT', ?)
                """;

        int inserted = jdbcTemplate.update(
                insertSql,
                conversationId,
                question.strip(),
                conversationId,
                answer.strip()
        );

        if (inserted != 2) {
            throw new IllegalStateException(
                    "Failed to save complete conversation exchange"
            );
        }

        return true;
    }

    public List<ConversationMessage> getRecentMessages(
            UUID conversationId,
            String ownerTokenHash,
            int limit) {

        validateAccess(conversationId, ownerTokenHash);

        Assert.isTrue(limit >= 1 && limit <= 100,
                "Message limit must be between 1 and 100");

        String sql = """
                SELECT id, role, content, created_at
                FROM (
                    SELECT
                        m.id,
                        m.role,
                        m.content,
                        m.created_at
                    FROM conversation_messages m
                    JOIN conversations c
                        ON c.id = m.conversation_id
                    WHERE c.id = ?
                    AND c.owner_token_hash = ?
                    AND c.expires_at > CURRENT_TIMESTAMP
                    ORDER BY m.id DESC
                    LIMIT ?
                ) recent
                ORDER BY id ASC
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new ConversationMessage(
                        rs.getLong("id"),
                        rs.getString("role"),
                        rs.getString("content"),
                        rs.getObject(
                                "created_at",
                                OffsetDateTime.class
                        )
                ),
                conversationId,
                ownerTokenHash,
                limit
        );
    }

    private void validateAccess(
            UUID conversationId,
            String ownerTokenHash) {

        Assert.notNull(conversationId,
                "Conversation ID is required");

        Assert.isTrue(
                ownerTokenHash != null
                        && ownerTokenHash.matches("[0-9a-f]{64}"),
                "Invalid owner token hash"
        );
    }
}
