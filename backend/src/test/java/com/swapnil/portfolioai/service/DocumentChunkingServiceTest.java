package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.DocumentChunk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DocumentChunkingServiceTest {

    private final DocumentChunkingService service =
            new DocumentChunkingService(5, 2);

    // Test 1: Small document
    @Test
    void shouldHandleSmallDocument() {

        List<DocumentChunk> chunks =
                service.chunkDocument("profile.md", "Java Developer");

        assertEquals(1, chunks.size());
        assertEquals("Java Developer", chunks.get(0).content());
    }

    // Test 2: Exact chunk size
    @Test
    void shouldHandleExactChunkSize() {

        List<DocumentChunk> chunks =
                service.chunkDocument("profile.md", "A B C D E");

        assertEquals(1, chunks.size());
        assertEquals("A B C D E", chunks.get(0).content());
    }

    // Test 3: Multiple chunks
    @Test
    void shouldCreateMultipleChunks() {

        List<DocumentChunk> chunks =
                service.chunkDocument(
                        "profile.md",
                        "A B C D E F G H I J"
                );

        assertEquals(3, chunks.size());
    }

    // Test 4: Verify overlapping content
    @Test
    void shouldMaintainOverlap() {

        List<DocumentChunk> chunks =
                service.chunkDocument(
                        "profile.md",
                        "A B C D E F G H I J"
                );

        assertEquals("A B C D E", chunks.get(0).content());
        assertEquals("D E F G H", chunks.get(1).content());
        assertEquals("G H I J", chunks.get(2).content());
    }

    // Test 5: Verify metadata
    @Test
    void shouldPreserveMetadata() {

        List<DocumentChunk> chunks =
                service.chunkDocument(
                        "resume.pdf",
                        "A B C D E F G H"
                );

        assertEquals("resume.pdf", chunks.get(0).source());
        assertEquals(0, chunks.get(0).chunkIndex());
        assertEquals(1, chunks.get(1).chunkIndex());

        assertEquals("resume.pdf#0", chunks.get(0).chunkId());
        assertEquals("resume.pdf#1", chunks.get(1).chunkId());
    }

    // Test 6: Reject blank content
    @Test
    void shouldRejectBlankContent() {

        assertThrows(IllegalArgumentException.class,
                () -> service.chunkDocument("profile.md", "   "));
    }

    // Test 7: Reject null content
    @Test
    void shouldRejectNullContent() {

        assertThrows(IllegalArgumentException.class,
                () -> service.chunkDocument("profile.md", null));
    }

    // Test 8: Reject blank source
    @Test
    void shouldRejectBlankSource() {

        assertThrows(IllegalArgumentException.class,
                () -> service.chunkDocument("", "Java Developer"));
    }

    // Test 9: Reject invalid chunk size
    @Test
    void shouldRejectInvalidChunkSize() {

        assertThrows(IllegalArgumentException.class,
                () -> new DocumentChunkingService(0, 0));
    }

    // Test 10: Reject negative overlap
    @Test
    void shouldRejectNegativeOverlap() {

        assertThrows(IllegalArgumentException.class,
                () -> new DocumentChunkingService(5, -1));
    }

    // Test 11: Prevent infinite loop
    @Test
    void shouldRejectOverlapEqualToChunkSize() {

        assertThrows(IllegalArgumentException.class,
                () -> new DocumentChunkingService(5, 5));
    }

    // Test 12: Support zero overlap
    @Test
    void shouldSupportZeroOverlap() {

        DocumentChunkingService noOverlap =
                new DocumentChunkingService(3, 0);

        List<DocumentChunk> chunks =
                noOverlap.chunkDocument("test.txt", "A B C D E F");

        assertEquals(2, chunks.size());
        assertEquals("A B C", chunks.get(0).content());
        assertEquals("D E F", chunks.get(1).content());
    }

    // Test 13: Handle irregular whitespace
    @Test
    void shouldNormalizeWhitespace() {

        List<DocumentChunk> chunks =
                service.chunkDocument(
                        "test.txt",
                        "  Java   Spring\nBoot\tDeveloper  "
                );

        assertEquals("Java Spring Boot Developer",
                chunks.get(0).content());
    }

    // Test 14: Verify unmodifiable result
    @Test
    void shouldReturnUnmodifiableList() {

        List<DocumentChunk> chunks =
                service.chunkDocument("test.txt", "Java Developer");

        assertThrows(UnsupportedOperationException.class,
                () -> chunks.clear());
    }
}