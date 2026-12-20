package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.repository.DocumentRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "KNOWLEDGE_PATH=../knowledge/samples",
        "spring.flyway.enabled=false"
})
@EnabledIfSystemProperty(
        named = "liveIngestion",
        matches = "true"
)
@Transactional
class DocumentIngestionIntegrationTest {

    @Autowired
    private DocumentIngestionService ingestionService;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldIngestDocumentAndPreventDuplicates()
            throws Exception {

        String source = "profile.md";

        // Prevent modification of an existing document
        assertTrue(
                documentRepository.findBySource(source).isEmpty(),
                "A document with this source already exists"
        );

        // First ingestion
        var first = ingestionService.ingestDocument(source);

        assertNotNull(first.documentId());
        assertEquals("INSERTED", first.status());
        assertTrue(first.chunkCount() > 0);

        System.out.println("First ingestion: " + first.status());
        System.out.println("Document ID: " + first.documentId());
        System.out.println("Chunks created: " + first.chunkCount());

        // Verify document storage
        var document = documentRepository
                .findBySource(source)
                .orElseThrow();

        assertEquals(first.documentId(), document.id());

        // Verify stored chunks
        Long storedChunks = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM document_chunks
                WHERE document_id = ?
                """,
                Long.class,
                first.documentId()
        );

        assertEquals(
                (long) first.chunkCount(),
                storedChunks.longValue()
        );

        // Verify vector dimensions
        Long validVectors = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM document_chunks
                WHERE document_id = ?
                AND vector_dims(embedding) = 768
                """,
                Long.class,
                first.documentId()
        );

        assertEquals(storedChunks, validVectors);

        System.out.println("Stored chunks: " + storedChunks);
        System.out.println("Valid 768D vectors: " + validVectors);

        // Repeat ingestion
        var second = ingestionService.ingestDocument(source);

        assertEquals("SKIPPED", second.status());
        assertEquals(first.documentId(), second.documentId());
        assertEquals(first.chunkCount(), second.chunkCount());

        System.out.println("Second ingestion: " + second.status());

        // Verify duplicate prevention
        Long finalCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM document_chunks
                WHERE document_id = ?
                """,
                Long.class,
                first.documentId()
        );

        assertEquals(storedChunks, finalCount);

        System.out.println("Duplicate prevention verified");
        System.out.println("Ingestion pipeline verified");
    }
}
