package com.swapnil.portfolioai.owner;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

class ResumePdfLimitsTest {
    private MockMultipartFile pdf(int pages, int lines, boolean encrypted) throws IOException {
        try (var doc = new PDDocument()) {
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (int pageNumber = 0; pageNumber < pages; pageNumber++) {
                var page = new PDPage();
                doc.addPage(page);
                try (var stream = new PDPageContentStream(doc, page)) {
                    stream.beginText();
                    stream.setFont(font, 8);
                    stream.newLineAtOffset(20, 750);
                    for (int line = 0; line < lines; line++) {
                        stream.showText("Example".repeat(10));
                        stream.newLineAtOffset(0, -12);
                    }
                    stream.endText();
                }
            }
            if (encrypted) {
                doc.protect(new StandardProtectionPolicy("test-owner", "", new AccessPermission()));
            }
            var bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            return new MockMultipartFile("file", "example.pdf", "application/pdf", bytes.toByteArray());
        }
    }

    @Test void acceptsTwelvePagesAndRejectsThirteen() throws IOException {
        assertTrue(ResumeReader.extract(pdf(12, 1, false)).startsWith("Example"));
        var tooMany = pdf(13, 1, false);
        assertThrows(IllegalArgumentException.class, () -> ResumeReader.extract(tooMany));
    }

    @Test void rejectsEncryptedPdfEvenWithEmptyReadPassword() throws IOException {
        var protectedFile = pdf(1, 1, true);
        assertThrows(IllegalArgumentException.class, () -> ResumeReader.extract(protectedFile));
    }

    @Test void stopsAtTextLimitEvenForSmallCompressedFiles() throws IOException {
        var longDocument = pdf(10, 30, false);
        assertTrue(longDocument.getSize() < 1_048_576);
        var error = assertThrows(IllegalArgumentException.class, () -> ResumeReader.extract(longDocument));
        assertEquals("PDF exceeds text limit", error.getMessage());
    }
}
