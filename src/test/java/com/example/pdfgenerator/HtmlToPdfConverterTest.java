package com.example.pdfgenerator;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlToPdfConverterTest {

    private final HtmlToPdfConverter converter = new HtmlToPdfConverter();

    @TempDir
    Path tempDir;

    @Test
    void convertsSimpleHtmlAndCreatesMissingOutputFolders() throws IOException {
        Path html = tempDir.resolve("hello.html");
        Files.writeString(html, "<html><body><h1>Hello iText</h1><p>Converted from HTML.</p></body></html>");
        Path pdf = tempDir.resolve("nested/out/hello.pdf");

        converter.convert(html, pdf);

        try (PdfDocument doc = new PdfDocument(new PdfReader(pdf.toFile()))) {
            assertEquals(1, doc.getNumberOfPages());
            String text = PdfTextExtractor.getTextFromPage(doc.getPage(1));
            assertTrue(text.contains("Hello iText"), text);
            assertTrue(text.contains("Converted from HTML."), text);
        }
    }

    @Test
    void convertsBundledSampleWithLinkedCssAndImage() throws IOException {
        // Maven runs tests from the project root, where the samples folder lives.
        Path html = Path.of("samples", "invoice.html");
        Path pdf = tempDir.resolve("invoice.pdf");

        converter.convert(html, pdf);

        try (PdfDocument doc = new PdfDocument(new PdfReader(pdf.toFile()))) {
            String text = PdfTextExtractor.getTextFromPage(doc.getPage(1));
            assertTrue(text.contains("INVOICE"), text);
            assertTrue(text.contains("7,292.40"), text);
            // The footer text comes from the @page rule in styles.css, so this proves the CSS was loaded.
            assertTrue(text.contains("Page 1 of 1"), text);
            // logo.svg is embedded as an XObject, which proves relative image paths resolved.
            assertFalse(doc.getPage(1).getResources().getResourceNames(PdfName.XObject).isEmpty(),
                    "Expected the logo image on page 1");
        }
    }

    @Test
    void missingHtmlFileFailsWithClearError() {
        Path missing = tempDir.resolve("does-not-exist.html");

        FileNotFoundException e = assertThrows(FileNotFoundException.class,
                () -> converter.convert(missing, tempDir.resolve("out.pdf")));

        assertTrue(e.getMessage().contains("does-not-exist.html"));
    }

    @Test
    void refusesToOverwriteTheInputFile() throws IOException {
        Path html = tempDir.resolve("page.html");
        Files.writeString(html, "<p>keep me</p>");

        assertThrows(IllegalArgumentException.class, () -> converter.convert(html, html));
        assertEquals("<p>keep me</p>", Files.readString(html));
    }
}
