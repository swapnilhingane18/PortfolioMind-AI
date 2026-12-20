package com.swapnil.portfolioai.repository;

import com.swapnil.portfolioai.dto.DocumentRecord;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(
        named = "liveDatabase",
        matches = "true"
)
class DocumentRepositoryIntegrationTest {

    @Test
    void shouldPerformDocumentCrudOperations() {

        DriverManagerDataSource dataSource =
                new DriverManagerDataSource();

        String host = System.getenv("DB_HOST");
        String port = System.getenv("DB_PORT");
        String database = System.getenv("DB_NAME");

        dataSource.setUrl(
                "jdbc:postgresql://" + host + ":" + port + "/" + database
        );

        dataSource.setUsername(System.getenv("DB_USERNAME"));
        dataSource.setPassword(System.getenv("DB_PASSWORD"));

        JdbcTemplate jdbcTemplate =
                new JdbcTemplate(dataSource);

        DocumentRepository repository =
                new DocumentRepository(jdbcTemplate);

        TransactionTemplate transaction =
                new TransactionTemplate(
                        new DataSourceTransactionManager(dataSource)
                );

        String source = "integration-test-" + UUID.randomUUID();

        String firstHash = "a".repeat(64);
        String updatedHash = "b".repeat(64);

        transaction.executeWithoutResult(status -> {

            status.setRollbackOnly();

            // Verify document does not exist
            assertTrue(repository.findBySource(source).isEmpty());

            // INSERT
            UUID id = repository.upsertDocument(
                    source,
                    "resume.pdf",
                    "pdf",
                    firstHash
            );

            assertNotNull(id);

            // SELECT
            DocumentRecord document =
                    repository.findBySource(source).orElseThrow();

            assertEquals(id, document.id());
            assertEquals("resume.pdf", document.fileName());
            assertEquals(firstHash, document.fileHash());

            // UPDATE
            UUID updatedId = repository.upsertDocument(
                    source,
                    "updated-resume.pdf",
                    "pdf",
                    updatedHash
            );

            assertEquals(id, updatedId);

            DocumentRecord updated =
                    repository.findBySource(source).orElseThrow();

            assertEquals(updatedHash, updated.fileHash());
            assertEquals("updated-resume.pdf", updated.fileName());

            // Verify no duplicate document
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM documents WHERE source = ?",
                    Long.class,
                    source
            );

            assertEquals(1L, count);

            // DELETE
            assertTrue(repository.deleteBySource(source));

            assertTrue(repository.findBySource(source).isEmpty());

            assertFalse(repository.deleteBySource(source));

            // Insert again to verify rollback
            repository.upsertDocument(
                    source,
                    "rollback-test.pdf",
                    "pdf",
                    firstHash
            );
        });

        // Confirm transaction rollback
        assertTrue(repository.findBySource(source).isEmpty());
    }
}
