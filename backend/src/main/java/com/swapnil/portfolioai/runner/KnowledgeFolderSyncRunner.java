package com.swapnil.portfolioai.runner;

import com.swapnil.portfolioai.service.DocumentIngestionService;
import com.swapnil.portfolioai.service.KnowledgeFolderSync;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "KNOWLEDGE_SYNC_ENABLED", havingValue = "true")
public class KnowledgeFolderSyncRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeFolderSyncRunner.class);
    private final DocumentIngestionService ingestion;
    private final Path directory;
    private final int maxFiles;

    public KnowledgeFolderSyncRunner(
            DocumentIngestionService ingestion,
            @Value("${KNOWLEDGE_PATH:}") String path,
            @Value("${KNOWLEDGE_SYNC_MAX_FILES:25}") int maxFiles,
            @Value("${ingest.enabled:${INGEST_ENABLED:false}}") boolean singleFileEnabled) {

        if (singleFileEnabled) {
            throw new IllegalStateException("Set INGEST_ENABLED=false before enabling folder sync");
        }
        if (path.isBlank()) {
            throw new IllegalArgumentException("Set KNOWLEDGE_PATH explicitly before enabling folder sync");
        }
        this.ingestion = ingestion;
        this.directory = Path.of(path).toAbsolutePath().normalize();
        this.maxFiles = maxFiles;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        var result = KnowledgeFolderSync.run(directory, maxFiles,
                name -> String.valueOf(ingestion.ingestDocument(name).status()),
                (name, failure) -> log.warn("Knowledge sync failed for {} ({})",
                        name.replaceAll("[\\p{Cntrl}]", "_"), failure.getClass().getSimpleName()));

        log.info("Knowledge sync: total={}, inserted={}, updated={}, skipped={}, failed={}",
                result.total(), result.inserted(), result.updated(), result.skipped(), result.failed());
        if (result.total() == 0) {
            log.warn("No supported documents in KNOWLEDGE_PATH. Existing database rows were retained.");
        }
        if (result.failed() != 0) {
            log.warn("Knowledge sync incomplete. Fix failed files and restart. Older answers may remain available.");
        }
    }
}
