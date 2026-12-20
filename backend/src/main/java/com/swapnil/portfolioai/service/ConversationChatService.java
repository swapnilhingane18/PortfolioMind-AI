package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.ConversationMessage;
import com.swapnil.portfolioai.dto.RagResponse;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ConversationChatService {

    private final ConversationMemoryService memory;
    private final ContextualQueryService queries;
    private final RagService rag;

    public ConversationChatService(ConversationMemoryService memory,
            ContextualQueryService queries, RagService rag) {
        this.memory = memory;
        this.queries = queries;
        this.rag = rag;
    }

    // Keep model calls outside database transactions.
    public Optional<RagResponse> chat(UUID id, String token, String question) {
        var session = memory.getHistory(id, token);
        if (session.isEmpty()) {
            return Optional.empty();
        }

        List<ConversationMessage> history = session.get();
        String query = queries.buildQuery(question, history);
        String references = query.equals(question.strip()) ? "" : recentTurns(history);
        RagResponse answer = rag.answer(question, query, references);

        // saveExchange checks ownership and expiration again after generation.
        if (!memory.saveExchange(id, token, question, answer.reply())) {
            return Optional.empty();
        }
        return Optional.of(answer);
    }

    private String recentTurns(List<ConversationMessage> history) {
        StringBuilder result = new StringBuilder();
        for (int i = Math.max(0, history.size() - 4); i < history.size(); i++) {
            ConversationMessage message = history.get(i);
            String text = message.content();
            int end = text.offsetByCodePoints(0, Math.min(600, text.codePointCount(0, text.length())));
            result.append(message.role()).append(": ").append(text, 0, end).append('\n');
        }
        return result.toString();
    }
}
