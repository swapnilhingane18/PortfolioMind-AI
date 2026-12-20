package com.swapnil.portfolioai.operations;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "MEMORY_CLEANUP_ENABLED", havingValue = "true")
public class ExpiredConversationCleanup {
    private static final Logger log = LoggerFactory.getLogger(ExpiredConversationCleanup.class);
    private final JdbcTemplate jdbc;
    private final int batchSize;

    public ExpiredConversationCleanup(JdbcTemplate jdbc,
            @Value("${MEMORY_CLEANUP_BATCH_SIZE:100}") int batchSize) {
        if (batchSize < 1 || batchSize > 1000) {
            throw new IllegalArgumentException("Cleanup batch size must be between 1 and 1000");
        }
        this.jdbc = jdbc;
        this.batchSize = batchSize;
    }

    // One atomic statement per run. V2 cascades deletion to conversation_messages.
    @Scheduled(initialDelay = 60000, fixedDelay = 900000)
    public void run() {
        int removed = deleteBatch();
        if (removed > 0) {
            log.info("Deleted {} expired conversations", removed);
        }
    }

    int deleteBatch() {
        return jdbc.update("""
                WITH expired AS (
                    SELECT id FROM conversations
                    WHERE expires_at <= CURRENT_TIMESTAMP
                    ORDER BY expires_at, id
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED
                )
                DELETE FROM conversations AS c
                USING expired
                WHERE c.id = expired.id AND c.expires_at <= CURRENT_TIMESTAMP
                """, batchSize);
    }
}
