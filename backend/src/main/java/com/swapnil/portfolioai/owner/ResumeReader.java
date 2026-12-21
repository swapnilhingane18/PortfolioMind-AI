package com.swapnil.portfolioai.owner;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.web.multipart.MultipartFile;

final class ResumeReader {
    private ResumeReader() {}

    static String extract(MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > 1_048_576) {
            throw new IllegalArgumentException("Choose a nonempty file up to 1 MiB.");
        }
        String name = String.valueOf(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        byte[] bytes = file.getBytes();
        String text;
        if (name.endsWith(".pdf")) {
            try (var pdf = Loader.loadPDF(bytes)) {
                if (pdf.isEncrypted() || pdf.getNumberOfPages() > 12) {
                    throw new IllegalArgumentException("Use an unlocked PDF of up to 12 pages or paste text.");
                }
                var reader = new PDFTextStripper();
                reader.setSortByPosition(true);
                text = reader.getText(pdf);
            }
        } else if (name.endsWith(".txt") || name.endsWith(".md")) {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } else {
            throw new IllegalArgumentException("Choose a PDF, TXT or Markdown file.");
        }
        return clean(text);
    }

    static String clean(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("No readable text. Paste text manually for scanned PDFs.");
        }
        String text = value.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r','\n').strip();
        if (text.isBlank() || text.length() > 20000 || text.indexOf(0) >= 0) {
            throw new IllegalArgumentException("Use 1 to 20,000 readable characters. You can paste a shorter version.");
        }
        return text;
    }
}
