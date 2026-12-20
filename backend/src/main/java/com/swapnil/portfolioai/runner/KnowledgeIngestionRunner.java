package com.swapnil.portfolioai.runner;

import com.swapnil.portfolioai.service.DocumentIngestionService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

@Component
@ConditionalOnProperty(
        name = "ingest.enabled",
        havingValue = "true"
)
public class KnowledgeIngestionRunner implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(KnowledgeIngestionRunner.class);

    private final DocumentIngestionService ingestionService;
    private final String documentPath;

    public KnowledgeIngestionRunner(
            DocumentIngestionService ingestionService,
            @Value("${ingest.file}") String documentPath) {

        this.ingestionService = ingestionService;
        this.documentPath = documentPath;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {

        Assert.hasText(
                documentPath,
                "Ingestion file must be configured"
        );

        log.info("Starting knowledge ingestion");

        var result =
                ingestionService.ingestDocument(documentPath);

        log.info("Ingestion status: {}", result.status());
        log.info("Document ID: {}", result.documentId());
        log.info("Chunks processed: {}", result.chunkCount());

        log.info("Knowledge ingestion completed successfully");
    }
}
