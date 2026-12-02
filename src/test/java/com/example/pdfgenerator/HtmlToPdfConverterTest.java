package com.example.pdfgenerator;

import com.itextpdf.kernel.pdf.PdfDictionary;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlToPdfConverterTest {

    // Maven runs tests from the project root, where the samples folder lives.
    private static final Path SAMPLES = Path.of("samples");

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
    void convertsSingleFileSampleWithAssetsFolder() throws IOException {
        Path pdf = tempDir.resolve("invoice.pdf");

        converter.convert(SAMPLES.resolve("invoice.html"), pdf);

        try (PdfDocument doc = new PdfDocument(new PdfReader(pdf.toFile()))) {
            PdfPage page = doc.getPage(1);
            String text = PdfTextExtractor.getTextFromPage(page);
            assertTrue(text.contains("INVOICE"), text);
            assertTrue(text.contains("7,292.40"), text);
            // The footer comes from the @page rule in the <style> block.
            assertTrue(text.contains("Page 1 of 1"), text);
            // assets/images/logo.svg is embedded as an XObject, so relative image paths resolved.
            assertFalse(page.getResources().getResourceNames(PdfName.XObject).isEmpty(),
                    "Expected the logo image on page 1");
            // The HTML has no @font-face rule; Arial comes from assets/fonts automatically.
            assertTrue(fontNames(page).stream().anyMatch(n -> n.contains("Arial")), fontNames(page).toString());
        }
    }

    @Test
    void registersFontsFromAssetsFolderNextToTheHtml() throws IOException {
        Path fonts = Files.createDirectories(tempDir.resolve(HtmlToPdfConverter.FONTS_DIR));
        Files.copy(SAMPLES.resolve("assets/fonts/ARIALBD.TTF"), fonts.resolve("ARIALBD.TTF"));
        Path html = tempDir.resolve("fonts.html");
        Files.writeString(html, "<p style=\"font-family: Arial; font-weight: bold\">Bold Arial</p>");
        Path pdf = tempDir.resolve("fonts.pdf");

        converter.convert(html, pdf);

        try (PdfDocument doc = new PdfDocument(new PdfReader(pdf.toFile()))) {
            List<String> names = fontNames(doc.getPage(1));
            assertTrue(names.stream().anyMatch(n -> n.contains("Arial-Bold")), names.toString());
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

    /** Base font names used directly on a page, e.g. "ABCDEF+Arial-BoldMT". */
    private static List<String> fontNames(PdfPage page) {
        List<String> names = new ArrayList<>();
        PdfDictionary fonts = page.getResources().getResource(PdfName.Font);
        if (fonts != null) {
            for (PdfName key : fonts.keySet()) {
                names.add(fonts.getAsDictionary(key).getAsName(PdfName.BaseFont).getValue());
            }
        }
        return names;
    }
}
