package com.swapnil.portfolioai.controller;

import com.swapnil.portfolioai.dto.ChatRequest;
import com.swapnil.portfolioai.service.ConversationChatService;
import com.swapnil.portfolioai.service.ConversationMemoryService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/conversations")
@ConditionalOnProperty(name = "MEMORY_ENABLED", havingValue = "true", matchIfMissing = true)
public class ConversationController {

    private final ConversationMemoryService memory;
    private final ConversationChatService chatService;

    public ConversationController(ConversationMemoryService memory,
            ConversationChatService chatService) {
        this.memory = memory;
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<?> create() {
        return response(201, memory.createSession());
    }

    @PostMapping("/{id}/chat")
    public ResponseEntity<?> chat(@PathVariable("id") UUID id,
            @RequestHeader(value = "X-Conversation-Token", required = false) String token,
            @Valid @RequestBody ChatRequest request) {
        var reply = chatService.chat(id, token, request.message());
        return reply.isPresent() ? response(200, reply.get()) : missing();
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<?> history(@PathVariable("id") UUID id,
            @RequestHeader(value = "X-Conversation-Token", required = false) String token) {
        var history = memory.getHistory(id, token);
        return history.isPresent() ? response(200, history.get()) : missing();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable("id") UUID id,
            @RequestHeader(value = "X-Conversation-Token", required = false) String token) {
        if (!memory.deleteSession(id, token)) {
            return missing();
        }
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private ResponseEntity<?> missing() {
        return response(404, Map.of("error", "Conversation unavailable."));
    }

    private ResponseEntity<?> response(int status, Object body) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<?> invalid() {
        return response(400, Map.of("error", "Invalid conversation ID or message."));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<?> databaseUnavailable() {
        return response(503, Map.of("error", "Conversation storage unavailable."));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<?> unavailable(RuntimeException failure) {
        if (failure instanceof MaxUploadSizeExceededException) {
            return response(413, Map.of("error", "Request exceeds the size limit."));
        }
        return response(502, Map.of("error", "Conversation request failed."));
    }
}
