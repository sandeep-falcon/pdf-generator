package com.example.pdfgenerator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfInspectorTest {

    // Maven runs tests from the project root, where the templates folder lives.
    private static final Path TEMPLATES = Path.of("templates");

    private final HtmlToPdfConverter converter = new HtmlToPdfConverter();
    private final PdfInspector inspector = new PdfInspector();

    @TempDir
    Path tempDir;

    @Test
    void reportsPagesFontsAndImagesOfTheInvoiceSample() throws IOException {
        Path pdf = tempDir.resolve("invoice.pdf");
        converter.convert(TEMPLATES.resolve("invoice.html"), pdf);

        PdfInspector.Report report = inspector.inspect(pdf, false);

        assertEquals(1, report.pageCount());
        PdfInspector.PageInfo page = report.pages().get(0);
        assertEquals(1, page.number());
        assertTrue(page.fonts().stream().anyMatch(f -> f.startsWith("Arial")), page.fonts().toString());
        // assets/images/logo.svg
        assertTrue(page.images() >= 1, "Expected the logo on page 1, got " + page.images());
        assertNull(page.text(), "Text is only extracted when asked for");
    }

    @Test
    void reportsFontNamesWithoutTheSubsetPrefix() throws IOException {
        Path fonts = Files.createDirectories(tempDir.resolve(HtmlToPdfConverter.FONTS_DIR));
        Files.copy(TEMPLATES.resolve("assets/fonts/ARIALBD.TTF"), fonts.resolve("ARIALBD.TTF"));
        Path html = tempDir.resolve("bold.html");
        Files.writeString(html, "<p style=\"font-family: Arial; font-weight: bold\">Bold Arial</p>");
        Path pdf = tempDir.resolve("bold.pdf");
        converter.convert(html, pdf);

        PdfInspector.PageInfo page = inspector.inspect(pdf, false).pages().get(0);

        assertTrue(page.fonts().stream().anyMatch(f -> f.startsWith("Arial-Bold")), page.fonts().toString());
        assertTrue(page.fonts().stream().noneMatch(f -> f.contains("+")), page.fonts().toString());
        assertEquals(0, page.images());
    }

    @Test
    void extractsTextPerPageWhenAsked() throws IOException {
        Path html = tempDir.resolve("two-pages.html");
        Files.writeString(html, "<p>First page</p><p style=\"page-break-before: always\">Second page</p>");
        Path pdf = tempDir.resolve("two-pages.pdf");
        converter.convert(html, pdf);

        PdfInspector.Report report = inspector.inspect(pdf, true);

        assertEquals(2, report.pageCount());
        assertEquals(2, report.pages().size());
        assertEquals(2, report.pages().get(1).number());
        assertTrue(report.pages().get(0).text().contains("First page"), report.pages().get(0).text());
        assertTrue(report.pages().get(1).text().contains("Second page"), report.pages().get(1).text());
    }

    @Test
    void missingPdfFailsWithClearError() {
        Path missing = tempDir.resolve("does-not-exist.pdf");

        FileNotFoundException e = assertThrows(FileNotFoundException.class,
                () -> inspector.inspect(missing, false));

        assertTrue(e.getMessage().contains("does-not-exist.pdf"));
    }
}
