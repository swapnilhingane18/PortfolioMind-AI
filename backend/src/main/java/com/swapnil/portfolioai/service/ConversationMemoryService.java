package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.ConversationMessage;
import com.swapnil.portfolioai.dto.ConversationSession;
import com.swapnil.portfolioai.repository.ConversationRepository;
import com.swapnil.portfolioai.repository.ConversationMessageRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ConversationMemoryService {

    private final ConversationRepository conversations;
    private final ConversationMessageRepository messages;
    private final ConversationTokenService tokenService;

    private final boolean enabled;
    private final int windowSize;
    private final int expiryHours;

    public ConversationMemoryService(
            ConversationRepository conversations,
            ConversationMessageRepository messages,
            ConversationTokenService tokenService,
            @Value("${MEMORY_ENABLED:true}") boolean enabled,
            @Value("${MEMORY_WINDOW_SIZE:10}") int windowSize,
            @Value("${MEMORY_EXPIRY_HOURS:24}") int expiryHours) {

        Assert.isTrue(
                windowSize >= 2
                        && windowSize <= 100
                        && windowSize % 2 == 0,
                "Memory window must be an even number between 2 and 100"
        );

        Assert.isTrue(expiryHours > 0,
                "Expiry hours must be positive");

        this.conversations = conversations;
        this.messages = messages;
        this.tokenService = tokenService;
        this.enabled = enabled;
        this.windowSize = windowSize;
        this.expiryHours = expiryHours;
    }

    public boolean isEnabled() {
        return enabled;
    }

    @Transactional
    public ConversationSession createSession() {

        requireEnabled();

        String token = tokenService.generateToken();
        String hash = tokenService.hashToken(token);

        UUID id = conversations.createConversation(
                hash, expiryHours
        );

        return new ConversationSession(id, token);
    }

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public Optional<List<ConversationMessage>> getHistory(
            UUID conversationId,
            String ownerToken) {

        requireEnabled();

        if (conversationId == null
                || !tokenService.isValidToken(ownerToken)) {
            return Optional.empty();
        }

        String hash = tokenService.hashToken(ownerToken);

        if (!conversations.isActiveConversation(
                conversationId, hash)) {
            return Optional.empty();
        }

        return Optional.of(
                messages.getRecentMessages(
                        conversationId, hash, windowSize
                )
        );
    }

    public boolean saveExchange(
            UUID conversationId,
            String ownerToken,
            String question,
            String answer) {

        requireEnabled();

        if (conversationId == null
                || !tokenService.isValidToken(ownerToken)) {
            return false;
        }

        String hash = tokenService.hashToken(ownerToken);

        return messages.saveExchange(
                conversationId, hash, question, answer
        );
    }

    public boolean deleteSession(
            UUID conversationId,
            String ownerToken) {

        requireEnabled();

        if (conversationId == null
                || !tokenService.isValidToken(ownerToken)) {
            return false;
        }

        String hash = tokenService.hashToken(ownerToken);

        return conversations.deleteConversation(
                conversationId, hash
        );
    }

    private void requireEnabled() {

        if (!enabled) {
            throw new IllegalStateException(
                    "Conversation memory is disabled"
            );
        }
    }
}
