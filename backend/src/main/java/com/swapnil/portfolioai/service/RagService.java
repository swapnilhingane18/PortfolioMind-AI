package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.RagResponse;
import com.swapnil.portfolioai.dto.SearchResult;

import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class RagService {

    private final SemanticSearchService searchService;
    private final AiGenerationService generationService;
    private final String systemPrompt;
    private final String fallbackMessage;

    public RagService(
            SemanticSearchService searchService,
            AiGenerationService generationService,
            @Value("${chatbot.rag.system-prompt:classpath:prompts/rag-system.txt}")
            Resource promptResource,
            @Value("${chatbot.rag.fallback:I could not find that information in the knowledge base.}")
            String fallbackMessage) throws IOException {

        this.searchService = searchService;
        this.generationService = generationService;

        this.systemPrompt = promptResource
                .getContentAsString(StandardCharsets.UTF_8)
                .strip();

        Assert.hasText(systemPrompt,
                "System prompt cannot be empty");

        this.fallbackMessage = fallbackMessage;
    }

    public RagResponse chat(String question) {

        Assert.hasText(question, "Question cannot be blank");

        List<SearchResult> results =
                searchService.search(question);

        if (results.isEmpty()) {
            return new RagResponse(
                    fallbackMessage,
                    List.of()
            );
        }

        String context = buildContext(results);

        String userPrompt = """
                Retrieved knowledge:

                %s

                User question:

                %s

                Answer using only the retrieved knowledge.
                """.formatted(context, question);

        String reply = generationService.generate(
                new SystemMessage(systemPrompt),
                new UserMessage(userPrompt)
        );

        List<RagResponse.SourceReference> sources =
                results.stream()
                        .map(result ->
                                new RagResponse.SourceReference(
                                        result.source(),
                                        result.chunkIndex(),
                                        result.similarity()
                                )
                        )
                        .toList();

        return new RagResponse(reply, sources);
    }

    private String buildContext(List<SearchResult> results) {

        StringBuilder context = new StringBuilder();

        for (int i = 0; i < results.size(); i++) {

            SearchResult result = results.get(i);

            context.append("[Document ")
                    .append(i + 1)
                    .append("]\n")
                    .append(result.content())
                    .append("\n\n");
        }

        return context.toString();
    }
}
