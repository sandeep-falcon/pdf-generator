package com.example.pdfgenerator;

import com.itextpdf.kernel.pdf.PdfDictionary;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfStream;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Reads a PDF back and reports, per page, the fonts and images it uses and optionally its text.
 * Used to check a conversion without opening the PDF in a viewer.
 */
public final class PdfInspector {

    /** Subset fonts are named like "ABCDEF+Arial-BoldMT"; the prefix changes on every conversion. */
    private static final Pattern SUBSET_PREFIX = Pattern.compile("^[A-Z]{6}\\+");

    /** What a PDF contains. */
    public record Report(int pageCount, List<PageInfo> pages) {
    }

    /**
     * One page of a {@link Report}.
     *
     * @param number page number, starting at 1
     * @param fonts  base font names used directly on the page, without subset prefix, sorted
     * @param images image and form XObjects on the page (SVG images become form XObjects)
     * @param text   the page text, or {@code null} when text was not requested
     */
    public record PageInfo(int number, List<String> fonts, int images, String text) {
    }

    /**
     * Inspects {@code pdfFile}.
     *
     * @param includeText whether to extract each page's text, which is slower
     * @throws FileNotFoundException if {@code pdfFile} does not exist
     * @throws IOException if the file can't be read
     */
    public Report inspect(Path pdfFile, boolean includeText) throws IOException {
        Path pdf = pdfFile.toAbsolutePath().normalize();
        if (!Files.isRegularFile(pdf)) {
            throw new FileNotFoundException("PDF file not found: " + pdf);
        }
        try (PdfDocument doc = new PdfDocument(new PdfReader(pdf.toFile()))) {
            int pageCount = doc.getNumberOfPages();
            List<PageInfo> pages = new ArrayList<>(pageCount);
            for (int i = 1; i <= pageCount; i++) {
                PdfPage page = doc.getPage(i);
                String text = includeText ? PdfTextExtractor.getTextFromPage(page) : null;
                pages.add(new PageInfo(i, fontNames(page), imageCount(page), text));
            }
            return new Report(pageCount, List.copyOf(pages));
        }
    }

    /** Base font names used directly on {@code page}, e.g. "Arial-BoldMT", without duplicates. */
    static List<String> fontNames(PdfPage page) {
        TreeSet<String> names = new TreeSet<>();
        PdfDictionary fonts = page.getResources().getResource(PdfName.Font);
        if (fonts != null) {
            for (PdfName key : fonts.keySet()) {
                PdfDictionary font = fonts.getAsDictionary(key);
                PdfName baseFont = font == null ? null : font.getAsName(PdfName.BaseFont);
                if (baseFont != null) {
                    names.add(SUBSET_PREFIX.matcher(baseFont.getValue()).replaceFirst(""));
                }
            }
        }
        return List.copyOf(names);
    }

    /** Number of image and form XObjects drawn directly on {@code page}. */
    static int imageCount(PdfPage page) {
        PdfDictionary xObjects = page.getResources().getResource(PdfName.XObject);
        if (xObjects == null) {
            return 0;
        }
        int count = 0;
        for (PdfName key : xObjects.keySet()) {
            PdfStream xObject = xObjects.getAsStream(key);
            PdfName subtype = xObject == null ? null : xObject.getAsName(PdfName.Subtype);
            if (PdfName.Image.equals(subtype) || PdfName.Form.equals(subtype)) {
                count++;
            }
        }
        return count;
    }
}
