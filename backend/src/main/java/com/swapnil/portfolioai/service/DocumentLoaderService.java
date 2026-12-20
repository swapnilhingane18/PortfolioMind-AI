package com.swapnil.portfolioai.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

@Service
public class DocumentLoaderService {

    public String loadDocument(Path filePath) throws IOException {

        // Validate the document path
        if (filePath == null || !Files.isRegularFile(filePath)) {
            throw new IllegalArgumentException(
                    "Invalid document path"
            );
        }

        // Extract filename and normalize its extension
        String fileName = filePath.getFileName()
                .toString()
                .toLowerCase(Locale.ROOT);

        String content;

        // Extract content based on document format
        if (fileName.endsWith(".pdf")) {

            content = extractPdfText(filePath);

        } else if (fileName.endsWith(".txt")
                || fileName.endsWith(".md")) {

            content = Files.readString(
                    filePath,
                    StandardCharsets.UTF_8
            );

        } else {

            throw new IllegalArgumentException(
                    "Unsupported document format"
            );
        }

        // Reject documents without readable text
        if (content.isBlank()) {
            throw new IllegalArgumentException(
                    "Document cannot be empty"
            );
        }

        // Remove leading and trailing whitespace
        return content.strip();
    }

    // Extract text from a PDF document
    private String extractPdfText(Path filePath)
            throws IOException {

        try (PDDocument document =
                     Loader.loadPDF(filePath.toFile())) {

            PDFTextStripper stripper = new PDFTextStripper();

            return stripper.getText(document);
        }
    }
}