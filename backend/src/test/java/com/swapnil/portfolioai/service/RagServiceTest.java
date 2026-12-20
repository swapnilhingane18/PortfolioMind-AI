package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.RagResponse;
import com.swapnil.portfolioai.dto.SearchResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RagServiceTest {

    private SemanticSearchService searchService;
    private ChatClient chatClient;
    private RagService ragService;

    private static final String FALLBACK =
            "Information unavailable.";

    @BeforeEach
    void setUp() throws Exception {

        searchService = mock(SemanticSearchService.class);

        chatClient = mock(
                ChatClient.class,
                RETURNS_DEEP_STUBS
        );

        ChatClient.Builder builder =
                mock(ChatClient.Builder.class);

        when(builder.build()).thenReturn(chatClient);

        ByteArrayResource resource = new ByteArrayResource(
                "Answer using supplied knowledge only."
                        .getBytes(StandardCharsets.UTF_8)
        );

        ragService = new RagService(
                searchService,
                new AiGenerationService(
                        builder,
                        "primary-test-model",
                        false,
                        ""
                ),
                resource,
                FALLBACK
        );
    }

    private SearchResult createResult() {

        return new SearchResult(
                UUID.randomUUID(),
                "profile.md",
                0,
                "Experienced Java and Spring Boot developer.",
                0.89
        );
    }

    private void mockReply(String reply) {

        var prompt = chatClient.prompt();

        when(prompt.messages(any(Message[].class)))
                .thenReturn(prompt);

        when(prompt.call().content())
                .thenReturn(reply);
    }

    @Test
    void shouldReturnGroundedAnswer() {

        when(searchService.search("What are the skills?"))
                .thenReturn(List.of(createResult()));

        mockReply("Java and Spring Boot.");

        RagResponse response =
                ragService.chat("What are the skills?");

        assertEquals("Java and Spring Boot.", response.reply());
    }

    @Test
    void shouldReturnSourceReferences() {

        when(searchService.search("Skills"))
                .thenReturn(List.of(createResult()));

        mockReply("Java and Spring Boot.");

        RagResponse response = ragService.chat("Skills");

        assertEquals(1, response.sources().size());

        assertEquals(
                "profile.md",
                response.sources().get(0).source()
        );

        assertEquals(
                0,
                response.sources().get(0).chunkIndex()
        );

        assertEquals(
                0.89,
                response.sources().get(0).similarity(),
                0.0001
        );
    }

    @Test
    void shouldReturnFallbackWhenNoKnowledgeExists() {

        when(searchService.search("Unknown question"))
                .thenReturn(List.of());

        RagResponse response =
                ragService.chat("Unknown question");

        assertEquals(FALLBACK, response.reply());
        assertTrue(response.sources().isEmpty());

        verifyNoInteractions(chatClient);
    }

    @Test
    void shouldRejectBlankQuestion() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ragService.chat("   ")
        );

        verifyNoInteractions(searchService);
    }

    @Test
    void shouldRejectNullQuestion() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ragService.chat(null)
        );

        verifyNoInteractions(searchService);
    }

    @Test
    void shouldRejectEmptyModelResponse() {

        when(searchService.search("Skills"))
                .thenReturn(List.of(createResult()));

        mockReply("   ");

        assertThrows(
                IllegalStateException.class,
                () -> ragService.chat("Skills")
        );
    }

    @Test
    void shouldRejectNullModelResponse() {

        when(searchService.search("Skills"))
                .thenReturn(List.of(createResult()));

        mockReply(null);

        assertThrows(
                IllegalStateException.class,
                () -> ragService.chat("Skills")
        );
    }

    @Test
    void shouldHandleMultipleSources() {

        SearchResult first = createResult();

        SearchResult second = new SearchResult(
                UUID.randomUUID(),
                "projects.md",
                1,
                "Built REST APIs using Spring Boot.",
                0.76
        );

        when(searchService.search("Experience"))
                .thenReturn(List.of(first, second));

        mockReply("Experienced in Java and REST APIs.");

        RagResponse response =
                ragService.chat("Experience");

        assertEquals(2, response.sources().size());

        assertEquals(
                "projects.md",
                response.sources().get(1).source()
        );
    }

    @Test
    void shouldTrimModelResponse() {

        when(searchService.search("Skills"))
                .thenReturn(List.of(createResult()));

        mockReply("   Java Developer   ");

        RagResponse response = ragService.chat("Skills");

        assertEquals("Java Developer", response.reply());
    }

    @Test
    void shouldPropagateRetrievalFailure() {

        when(searchService.search("Skills"))
                .thenThrow(
                        new IllegalStateException("Search failed")
                );

        assertThrows(
                IllegalStateException.class,
                () -> ragService.chat("Skills")
        );

        verifyNoInteractions(chatClient);
    }
}
