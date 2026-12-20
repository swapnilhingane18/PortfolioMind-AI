package com.swapnil.portfolioai.operations;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"MEMORY_CLEANUP_ENABLED=false", "ingest.enabled=false",
        "KNOWLEDGE_SYNC_ENABLED=false", "spring.flyway.enabled=false"})
@Transactional
@EnabledIfSystemProperty(named = "liveCleanup", matches = "true")
class ExpiredConversationCleanupIntegrationTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void removesOnlyExpiredRowsInBatches() {
        // Use transaction-local PostgreSQL tables instead of the real portfolio tables.
        jdbc.execute("CREATE TEMP TABLE conversations (id uuid PRIMARY KEY, expires_at timestamptz NOT NULL) ON COMMIT DROP");
        jdbc.execute("""
                CREATE TEMP TABLE conversation_messages (
                    conversation_id uuid REFERENCES pg_temp.conversations(id) ON DELETE CASCADE
                ) ON COMMIT DROP
                """);
        jdbc.update("""
                INSERT INTO pg_temp.conversations VALUES
                    (gen_random_uuid(), CURRENT_TIMESTAMP - INTERVAL '1 day'),
                    (gen_random_uuid(), CURRENT_TIMESTAMP),
                    (gen_random_uuid(), CURRENT_TIMESTAMP + INTERVAL '1 day')
                """);
        jdbc.update("INSERT INTO pg_temp.conversation_messages SELECT id FROM pg_temp.conversations");
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT 'conversations'::regclass = 'pg_temp.conversations'::regclass", Boolean.class));
        var cleanup = new ExpiredConversationCleanup(jdbc, 1);
        assertEquals(1, cleanup.deleteBatch());
        assertEquals(1, cleanup.deleteBatch());
        assertEquals(0, cleanup.deleteBatch());
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM pg_temp.conversations WHERE expires_at > CURRENT_TIMESTAMP", Integer.class));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM pg_temp.conversation_messages", Integer.class));
    }
}
