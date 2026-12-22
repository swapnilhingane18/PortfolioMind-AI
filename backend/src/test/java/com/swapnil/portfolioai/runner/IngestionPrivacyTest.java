package com.swapnil.portfolioai.runner;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.swapnil.portfolioai.service.DocumentIngestionService;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IngestionPrivacyTest {
    @Test void logsExcludeFilenamesAndProviderDetails(@TempDir Path folder) throws Exception {
        String filename = "sensitive-example.txt";
        Files.writeString(folder.resolve(filename), "example");
        var ingestion = mock(DocumentIngestionService.class);
        when(ingestion.ingestDocument(filename)).thenThrow(new IllegalStateException("sensitive-provider-body"));
        var logger = (Logger) LoggerFactory.getLogger(KnowledgeFolderSyncRunner.class.getPackageName());
        var events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            new KnowledgeFolderSyncRunner(ingestion, folder.toString(), 1, false).run(null);
            var single = new KnowledgeIngestionRunner(ingestion, filename);
            var error = assertThrows(IllegalStateException.class, () -> single.run(null));
            assertNull(error.getCause());
            assertFalse(error.getMessage().contains("sensitive"));
            verify(ingestion, times(2)).ingestDocument(filename);
            assertTrue(events.list.stream().anyMatch(e -> e.getFormattedMessage().contains("failed")));
            for (var event : events.list) {
                assertFalse(event.getFormattedMessage().contains("sensitive"));
                assertNull(event.getThrowableProxy());
            }
        } finally {
            logger.detachAppender(events);
            events.stop();
        }
    }
}
