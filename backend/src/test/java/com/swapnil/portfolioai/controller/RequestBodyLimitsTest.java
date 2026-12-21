package com.swapnil.portfolioai.controller;

import com.swapnil.portfolioai.dto.ChatRequest;
import com.swapnil.portfolioai.service.ChatService;
import com.swapnil.portfolioai.service.ConversationChatService;
import com.swapnil.portfolioai.service.ConversationMemoryService;
import com.swapnil.portfolioai.service.RagService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RequestBodyLimitsTest {
    @Test
    void rejectsOversizedAndInvalidMessagesBeforeCallingServices() throws Exception {
        var chat = mock(ChatService.class);
        var rag = mock(RagService.class);
        var conversations = mock(ConversationChatService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new ChatController(chat), new RagController(rag),
                new ConversationController(mock(ConversationMemoryService.class), conversations))
                .setControllerAdvice(new RequestBodyLimits()).build();
        for (String path : new String[]{"/api/chat", "/api/rag/chat", "/api/conversations/" + UUID.randomUUID() + "/chat"}) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"message\":\"hi\"}" + " ".repeat(16384))).andExpect(status().is(413));
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"message\":\"hi\\u0000\"}")).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(chat, rag, conversations);
    }

    @Test
    void boundsUnknownLengthJsonAndAllowsLargerOwnerDrafts() throws Exception {
        var limits = new RequestBodyLimits();
        var body = new MockHttpInputMessage(new byte[20_000]);
        assertEquals(-1, body.getHeaders().getContentLength());
        assertThrows(MaxUploadSizeExceededException.class,
                () -> limits.beforeBodyRead(body, null, ChatRequest.class, null));
        var owner = limits.beforeBodyRead(new MockHttpInputMessage(new byte[128 * 1024]), null, Object.class, null);
        assertEquals(128 * 1024, owner.getBody().readAllBytes().length);
        assertThrows(MaxUploadSizeExceededException.class, () -> limits.beforeBodyRead(
                new MockHttpInputMessage(new byte[128 * 1024 + 1]), null, Object.class, null));
    }
}
