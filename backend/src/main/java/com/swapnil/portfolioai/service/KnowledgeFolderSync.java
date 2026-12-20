package com.swapnil.portfolioai.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

/** One non-recursive pass. The existing ingestion service owns hashing and transactions. */
public final class KnowledgeFolderSync {

    private KnowledgeFolderSync() {}

    @FunctionalInterface
    public interface Ingest {
        String process(String filename) throws Exception;
    }

    public record Summary(int inserted, int updated, int skipped, int failed) {
        public int total() {
            return inserted + updated + skipped + failed;
        }
    }

    public static Summary run(Path directory, int maxFiles, Ingest ingest,
            BiConsumer<String, Exception> onFailure) throws IOException, InterruptedException {

        if (maxFiles < 1) {
            throw new IllegalArgumentException("KNOWLEDGE_SYNC_MAX_FILES must be positive");
        }
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("KNOWLEDGE_PATH must point to an existing, non-symlink directory");
        }

        List<Path> candidates;
        try (var paths = Files.list(directory)) {
            candidates = paths.filter(KnowledgeFolderSync::eligible)
                    .limit((long) maxFiles + 1)
                    .sorted()
                    .toList();
        }

        if (candidates.size() > maxFiles) {
            throw new IllegalStateException("Too many files. Review KNOWLEDGE_PATH and KNOWLEDGE_SYNC_MAX_FILES");
        }

        int inserted = 0, updated = 0, skipped = 0, failed = 0;
        for (Path file : candidates) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Folder sync interrupted");
            }
            String name = file.getFileName().toString();
            try {
                if (!eligible(file)) {
                    throw new IOException("File changed during scan");
                }
                switch (ingest.process(name)) {
                    case "INSERTED" -> inserted++;
                    case "UPDATED" -> updated++;
                    case "SKIPPED" -> skipped++;
                    default -> throw new IllegalStateException("Unexpected ingestion status");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw ex;
            } catch (Exception ex) {
                failed++;
                onFailure.accept(name, ex);
            }
        }
        return new Summary(inserted, updated, skipped, failed);
    }

    private static boolean eligible(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return !name.startsWith(".") && !name.startsWith("~")
                && (name.endsWith(".md") || name.endsWith(".txt") || name.endsWith(".pdf"))
                && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
    }
}
