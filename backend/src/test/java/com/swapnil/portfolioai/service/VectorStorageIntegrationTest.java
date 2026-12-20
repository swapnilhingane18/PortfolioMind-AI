package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.DocumentChunk;
import com.swapnil.portfolioai.repository.DocumentRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringJUnitConfig(VectorStorageIntegrationTest.Config.class)
@EnabledIfSystemProperty(named = "liveDatabase", matches = "true")
class VectorStorageIntegrationTest {

    @Configuration
    @EnableTransactionManagement
    @Import({DocumentRepository.class, VectorStorageService.class})
    static class Config {

        @Bean
        DataSource dataSource() {

            DriverManagerDataSource ds =
                    new DriverManagerDataSource();

            ds.setUrl(
                    "jdbc:postgresql://"
                    + System.getenv("DB_HOST")
                    + ":" + System.getenv("DB_PORT")
                    + "/" + System.getenv("DB_NAME")
            );

            ds.setUsername(System.getenv("DB_USERNAME"));
            ds.setPassword(System.getenv("DB_PASSWORD"));

            return ds;
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource ds) {
            return new JdbcTemplate(ds);
        }

        @Bean
        PlatformTransactionManager transactionManager(DataSource ds) {
            return new DataSourceTransactionManager(ds);
        }
    }

    @Autowired
    private VectorStorageService storageService;

    @Autowired
    private DocumentRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private float[] createVector(int position) {

        float[] vector = new float[768];
        vector[position] = 1.0f;

        return vector;
    }

    @Test
    void shouldStoreAndReplaceVectors() {

        String source = "vector-test-" + UUID.randomUUID();

        try {

            List<DocumentChunk> chunks = List.of(
                    new DocumentChunk(
                            source + "#0", source, 0,
                            "Java Backend Developer"
                    ),
                    new DocumentChunk(
                            source + "#1", source, 1,
                            "Spring Boot Developer"
                    )
            );

            List<float[]> vectors = List.of(
                    createVector(0),
                    createVector(1)
            );

            UUID id = storageService.storeDocument(
                    source,
                    "profile.md",
                    "md",
                    "a".repeat(64),
                    chunks,
                    vectors,
                    "test-model"
            );

            assertNotNull(id);

            Long count = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM document_chunks
                    WHERE document_id = ?
                    """,
                    Long.class, id
            );

            assertEquals(2L, count);

            Integer dimensions = jdbcTemplate.queryForObject(
                    """
                    SELECT vector_dims(embedding)
                    FROM document_chunks
                    WHERE document_id = ? AND chunk_index = 0
                    """,
                    Integer.class, id
            );

            assertEquals(768, dimensions);

            // Replace existing chunks
            UUID updatedId = storageService.storeDocument(
                    source,
                    "profile.md",
                    "md",
                    "b".repeat(64),
                    List.of(new DocumentChunk(
                            source + "#0", source, 0,
                            "Updated Java Developer"
                    )),
                    List.of(createVector(2)),
                    "test-model"
            );

            assertEquals(id, updatedId);

            Long updatedCount = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM document_chunks
                    WHERE document_id = ?
                    """,
                    Long.class, id
            );

            assertEquals(1L, updatedCount);

            String content = jdbcTemplate.queryForObject(
                    """
                    SELECT content FROM document_chunks
                    WHERE document_id = ?
                    """,
                    String.class, id
            );

            assertEquals("Updated Java Developer", content);

        } finally {
            repository.deleteBySource(source);
        }
    }

    @Test
    void shouldRejectInvalidDimensions() {

        String source = "invalid-vector-" + UUID.randomUUID();

        try {

            assertThrows(IllegalArgumentException.class,
                    () -> storageService.storeDocument(
                            source,
                            "test.md",
                            "md",
                            "a".repeat(64),
                            List.of(new DocumentChunk(
                                    source + "#0", source, 0,
                                    "Java Developer"
                            )),
                            List.of(new float[100]),
                            "test-model"
                    )
            );

            assertTrue(repository.findBySource(source).isEmpty());

        } finally {
            repository.deleteBySource(source);
        }
    }

    @Test
    void shouldRollbackOnDatabaseFailure() {

        String source = "rollback-vector-" + UUID.randomUUID();

        try {

            UUID id = storageService.storeDocument(
                    source,
                    "test.md",
                    "md",
                    "a".repeat(64),
                    List.of(new DocumentChunk(
                            source + "#0", source, 0,
                            "Original Content"
                    )),
                    List.of(createVector(0)),
                    "test-model"
            );

            // PostgreSQL rejects null characters inside TEXT
            String invalidContent = "Invalid" + (char) 0 + "Content";

            assertThrows(DataAccessException.class,
                    () -> storageService.storeDocument(
                            source,
                            "test.md",
                            "md",
                            "b".repeat(64),
                            List.of(new DocumentChunk(
                                    source + "#0", source, 0,
                                    invalidContent
                            )),
                            List.of(createVector(1)),
                            "test-model"
                    )
            );

            // Confirm original document hash was restored
            assertEquals(
                    "a".repeat(64),
                    repository.findBySource(source)
                            .orElseThrow()
                            .fileHash()
            );

            // Confirm original chunk was restored
            String originalContent = jdbcTemplate.queryForObject(
                    """
                    SELECT content FROM document_chunks
                    WHERE document_id = ? AND chunk_index = 0
                    """,
                    String.class, id
            );

            assertEquals("Original Content", originalContent);

        } finally {
            repository.deleteBySource(source);
        }
    }
}
