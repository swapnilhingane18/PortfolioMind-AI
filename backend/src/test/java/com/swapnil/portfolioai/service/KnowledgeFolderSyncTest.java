package com.swapnil.portfolioai.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class KnowledgeFolderSyncTest {

    @TempDir Path directory;

    @Test
    void scansOnlySupportedTopLevelFilesInOrder() throws Exception {
        for (String name : new String[]{"c.PDF", "b.txt", "a.md", ".hidden.md", "~temp.pdf", "ignore.csv"}) {
            Files.createFile(directory.resolve(name));
        }
        Files.createFile(Files.createDirectory(directory.resolve("nested")).resolve("other.md"));
        var seen = new ArrayList<String>();
        var result = KnowledgeFolderSync.run(directory, 3, name -> {
            seen.add(name);
            return switch (name) {
                case "a.md" -> "INSERTED";
                case "b.txt" -> "UPDATED";
                default -> "SKIPPED";
            };
        }, (name, failure) -> fail(failure));
        assertEquals(java.util.List.of("a.md", "b.txt", "c.PDF"), seen);
        assertEquals(new KnowledgeFolderSync.Summary(1, 1, 1, 0), result);
    }

    @Test
    void continuesAfterOneBadFile() throws Exception {
        Files.createFile(directory.resolve("a.pdf"));
        Files.createFile(directory.resolve("b.md"));
        var errors = new ArrayList<String>();
        var result = KnowledgeFolderSync.run(directory, 5, name -> {
            if (name.endsWith(".pdf")) throw new IOException("damaged test file");
            return "INSERTED";
        }, (name, failure) -> errors.add(name));
        assertEquals(java.util.List.of("a.pdf"), errors);
        assertEquals(new KnowledgeFolderSync.Summary(1, 0, 0, 1), result);
    }

    @Test
    void checksCapBeforeStartingAnyIngestion() throws Exception {
        Files.createFile(directory.resolve("one.md"));
        Files.createFile(directory.resolve("two.txt"));
        assertThrows(IllegalStateException.class, () -> KnowledgeFolderSync.run(
                directory, 1, name -> fail("unexpected call"), (name, failure) -> fail(failure)));
    }

    @Test
    void emptyDirectoryAndMissingDirectoryAreDifferent() throws Exception {
        assertEquals(0, KnowledgeFolderSync.run(directory, 5, name -> fail("unexpected call"),
                (name, failure) -> fail(failure)).total());
        assertThrows(IOException.class, () -> KnowledgeFolderSync.run(directory.resolve("missing"),
                5, name -> "INSERTED", (name, failure) -> fail(failure)));
    }
}
