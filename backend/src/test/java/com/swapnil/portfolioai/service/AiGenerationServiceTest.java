package com.swapnil.portfolioai.service;

import com.google.genai.errors.ApiException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.prompt.ChatOptions;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiGenerationServiceTest {

    private ChatClient chatClient;
    private ChatClient.Builder builder;

    private ChatClient.ChatClientRequestSpec primary;
    private ChatClient.ChatClientRequestSpec fallback;

    private AiGenerationService service;

    private static final String PRIMARY_MODEL =
            "gemini-3.5-flash-lite";

    private static final String FALLBACK_MODEL =
            "gemini-3.1-flash-lite";

    @BeforeEach
    void setUp() {

        builder = mock(ChatClient.Builder.class);
        chatClient = mock(ChatClient.class);

        primary = mock(
                ChatClient.ChatClientRequestSpec.class,
                RETURNS_DEEP_STUBS
        );

        fallback = mock(
                ChatClient.ChatClientRequestSpec.class,
                RETURNS_DEEP_STUBS
        );

        when(builder.build()).thenReturn(chatClient);

        when(chatClient.prompt())
                .thenReturn(primary, fallback);

        when(primary.messages(any(Message[].class)))
                .thenReturn(primary);

        when(fallback.messages(any(Message[].class)))
                .thenReturn(fallback);

        when(fallback.options(any(ChatOptions.Builder.class)))
                .thenReturn(fallback);

        service = new AiGenerationService(
                builder,
                PRIMARY_MODEL,
                true,
                FALLBACK_MODEL
        );
    }

    @Test
    void shouldUsePrimaryModelSuccessfully() {

        when(primary.call().content())
                .thenReturn("Primary response");

        String reply = service.generate(
                new UserMessage("Hello")
        );

        assertEquals("Primary response", reply);
        verify(chatClient, times(1)).prompt();
    }

    @Test
    void shouldFallbackWhenPrimaryReturns503() {

        when(primary.call().content())
                .thenThrow(new ApiException(
                        503, "UNAVAILABLE", "Service unavailable"));

        when(fallback.call().content())
                .thenReturn("Fallback response");

        String reply = service.generate(
                new UserMessage("Hello")
        );

        assertEquals("Fallback response", reply);

        verify(chatClient, times(2)).prompt();

        verify(fallback).options(
                argThat((ChatOptions.Builder<?> options) ->
                        FALLBACK_MODEL.equals(
                                options.build().getModel()
                        ))
        );
    }

    @Test
    void shouldHandleWrappedProviderException() {

        when(primary.call().content())
                .thenThrow(new RuntimeException(
                        new ApiException(
                                500, "INTERNAL", "Server error")));

        when(fallback.call().content())
                .thenReturn("Recovered");

        assertEquals("Recovered",
                service.generate(new UserMessage("Hello")));
    }

    @Test
    void shouldNotFallbackForAuthenticationFailure() {

        when(primary.call().content())
                .thenThrow(new ApiException(
                        401, "UNAUTHENTICATED", "Invalid key"));

        assertThrows(ApiException.class,
                () -> service.generate(new UserMessage("Hello")));

        verify(chatClient, times(1)).prompt();
    }

    @Test
    void shouldNotFallbackForBadRequest() {

        when(primary.call().content())
                .thenThrow(new ApiException(
                        400, "INVALID_ARGUMENT", "Bad request"));

        assertThrows(ApiException.class,
                () -> service.generate(new UserMessage("Hello")));

        verify(chatClient, times(1)).prompt();
    }

    @Test
    void shouldNotFallbackWhenDisabled() {

        service = new AiGenerationService(
                builder,
                PRIMARY_MODEL,
                false,
                FALLBACK_MODEL
        );

        when(primary.call().content())
                .thenThrow(new ApiException(
                        503, "UNAVAILABLE", "Service unavailable"));

        assertThrows(ApiException.class,
                () -> service.generate(new UserMessage("Hello")));

        verify(chatClient, times(1)).prompt();
    }

    @Test
    void shouldPropagateFailureWhenBothModelsFail() {

        when(primary.call().content())
                .thenThrow(new ApiException(
                        503, "UNAVAILABLE", "Primary failed"));

        when(fallback.call().content())
                .thenThrow(new ApiException(
                        503, "UNAVAILABLE", "Fallback failed"));

        assertThrows(ApiException.class,
                () -> service.generate(new UserMessage("Hello")));

        verify(chatClient, times(2)).prompt();
    }

    @Test
    void shouldPreserveOriginalMessagesDuringFallback() {

        Message[] messages = {
                new SystemMessage("Use retrieved knowledge only."),
                new UserMessage("What are my skills?")
        };

        when(primary.call().content())
                .thenThrow(new ApiException(
                        503, "UNAVAILABLE", "Primary failed"));

        when(fallback.call().content())
                .thenReturn("Java and Spring Boot");

        service.generate(messages);

        verify(primary).messages(messages);
        verify(fallback).messages(messages);
    }

    @Test
    void shouldRejectEmptyResponse() {

        when(primary.call().content()).thenReturn("   ");

        assertThrows(IllegalStateException.class,
                () -> service.generate(new UserMessage("Hello")));

        verify(chatClient, times(1)).prompt();
    }

    @Test
    void shouldRejectEmptyMessages() {

        assertThrows(IllegalArgumentException.class,
                () -> service.generate());

        verifyNoInteractions(chatClient);
    }

    @Test
    void shouldRejectIdenticalModels() {

        assertThrows(IllegalArgumentException.class,
                () -> new AiGenerationService(
                        builder,
                        PRIMARY_MODEL,
                        true,
                        PRIMARY_MODEL
                ));
    }

    @Test
    void shouldRejectMissingFallbackModel() {

        assertThrows(IllegalArgumentException.class,
                () -> new AiGenerationService(
                        builder,
                        PRIMARY_MODEL,
                        true,
                        " "
                ));
    }
}
