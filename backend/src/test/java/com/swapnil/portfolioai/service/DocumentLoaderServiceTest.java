package com.swapnil.portfolioai.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DocumentLoaderServiceTest {

    private final DocumentLoaderService service =
            new DocumentLoaderService();

    @TempDir
    Path tempDir;

    // Test 1: Read Markdown file
    @Test
    void shouldReadMarkdown() throws IOException {

        Path file = tempDir.resolve("profile.md");
        Files.writeString(file, "Java Developer");

        assertEquals("Java Developer",
                service.loadDocument(file));
    }

    // Test 2: Read text file
    @Test
    void shouldReadTextFile() throws IOException {

        Path file = tempDir.resolve("profile.txt");
        Files.writeString(file, "Spring Boot");

        assertEquals("Spring Boot",
                service.loadDocument(file));
    }

    // Test 3: Support uppercase extensions
    @Test
    void shouldSupportUppercaseExtension() throws IOException {

        Path file = tempDir.resolve("PROFILE.MD");
        Files.writeString(file, "Developer");

        assertEquals("Developer",
                service.loadDocument(file));
    }

    // Test 4: Remove unnecessary whitespace
    @Test
    void shouldRemoveExtraWhitespace() throws IOException {

        Path file = tempDir.resolve("profile.txt");
        Files.writeString(file, "  Java  ");

        assertEquals("Java", service.loadDocument(file));
    }

    // Test 5: Reject empty files
    @Test
    void shouldRejectEmptyFile() throws IOException {

        Path file = tempDir.resolve("empty.txt");
        Files.writeString(file, "   ");

        assertThrows(IllegalArgumentException.class,
                () -> service.loadDocument(file));
    }

    // Test 6: Reject unsupported formats
    @Test
    void shouldRejectUnsupportedFormat() throws IOException {

        Path file = tempDir.resolve("image.png");
        Files.createFile(file);

        assertThrows(IllegalArgumentException.class,
                () -> service.loadDocument(file));
    }

    // Test 7: Reject missing files
    @Test
    void shouldRejectMissingFile() {

        Path file = tempDir.resolve("missing.txt");

        assertThrows(IllegalArgumentException.class,
                () -> service.loadDocument(file));
    }

    // Test 8: Reject null paths
    @Test
    void shouldRejectNullPath() {

        assertThrows(IllegalArgumentException.class,
                () -> service.loadDocument(null));
    }

    // Test 9: Reject directories
    @Test
    void shouldRejectDirectory() {

        assertThrows(IllegalArgumentException.class,
                () -> service.loadDocument(tempDir));
    }

    // Test 10: Extract text from a valid PDF
    @Test
    void shouldReadPdfFile() throws IOException {

        Path file = tempDir.resolve("resume.pdf");

        try (PDDocument document = new PDDocument()) {

            PDPage page = new PDPage();
            document.addPage(page);

            try (PDPageContentStream stream =
                         new PDPageContentStream(document, page)) {

                stream.beginText();

                stream.setFont(
                        new PDType1Font(
                                Standard14Fonts.FontName.HELVETICA
                        ), 12
                );

                stream.newLineAtOffset(50, 700);
                stream.showText("Java Developer");
                stream.endText();
            }

            document.save(file.toFile());
        }

        String result = service.loadDocument(file);

        assertEquals("Java Developer", result);
    }

    // Test 11: Reject PDF without readable text
    @Test
    void shouldRejectEmptyPdf() throws IOException {

        Path file = tempDir.resolve("empty.pdf");

        try (PDDocument document = new PDDocument()) {

            document.addPage(new PDPage());
            document.save(file.toFile());
        }

        assertThrows(IllegalArgumentException.class,
                () -> service.loadDocument(file));
    }

    // Test 12: Reject corrupted PDF
    @Test
    void shouldRejectCorruptedPdf() throws IOException {

        Path file = tempDir.resolve("corrupted.pdf");

        Files.writeString(file, "Invalid PDF Content");

        assertThrows(IOException.class,
                () -> service.loadDocument(file));
    }
}