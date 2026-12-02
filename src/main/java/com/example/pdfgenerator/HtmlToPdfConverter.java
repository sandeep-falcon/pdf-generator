package com.example.pdfgenerator;

import com.itextpdf.html2pdf.ConverterProperties;
import com.itextpdf.html2pdf.HtmlConverter;
import com.itextpdf.html2pdf.resolver.font.DefaultFontProvider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Converts a single-file HTML document (HTML with its CSS in a {@code <style>} block) into a PDF
 * using iText pdfHTML.
 *
 * <p>The HTML file is expected to sit next to an {@code assets} folder:
 * <pre>
 * my-document.html
 * assets/
 *     fonts/    .ttf/.otf files, loaded automatically
 *     images/   referenced as src="assets/images/..."
 * </pre>
 */
public final class HtmlToPdfConverter {

    /** Folder, relative to the HTML file, whose fonts are registered automatically. */
    static final String FONTS_DIR = "assets/fonts";

    private static final Pattern FONT_FILE = Pattern.compile("(?i).+\\.(ttf|otf)");
    private static final Logger LOGGER = LoggerFactory.getLogger(HtmlToPdfConverter.class);

    /**
     * Converts {@code htmlFile} to {@code pdfFile}. Missing parent folders of {@code pdfFile} are
     * created, and an existing file at that path is overwritten.
     *
     * @throws FileNotFoundException if {@code htmlFile} does not exist
     * @throws IOException if reading the HTML or writing the PDF fails
     */
    public void convert(Path htmlFile, Path pdfFile) throws IOException {
        Path html = htmlFile.toAbsolutePath().normalize();
        Path pdf = pdfFile.toAbsolutePath().normalize();

        if (!Files.isRegularFile(html)) {
            throw new FileNotFoundException("HTML file not found: " + html);
        }
        if (html.equals(pdf)) {
            throw new IllegalArgumentException("Output path must differ from the input HTML file: " + pdf);
        }
        Files.createDirectories(pdf.getParent());

        Path htmlFolder = html.getParent();
        ConverterProperties properties = new ConverterProperties();
        // Relative paths inside the HTML, such as src="assets/images/logo.png" or
        // url('assets/fonts/ARIAL.TTF'), are resolved against the folder that contains the HTML file.
        properties.setBaseUri(htmlFolder.toUri().toString());

        Path fontsDir = htmlFolder.resolve(FONTS_DIR);
        if (Files.isDirectory(fontsDir)) {
            properties.setFontProvider(fontProviderWith(fontsDir));
        }

        try {
            HtmlConverter.convertToPdf(html.toFile(), pdf.toFile(), properties);
        } catch (IOException | RuntimeException e) {
            // Don't leave a half-written PDF behind.
            Files.deleteIfExists(pdf);
            throw e;
        }
    }

    /**
     * Same fonts pdfHTML uses by default (standard PDF fonts and the fonts shipped with pdfHTML, no
     * system fonts), plus every .ttf/.otf file in {@code fontsDir} and its subfolders, so CSS such as
     * {@code font-family: "Arial"} works without an {@code @font-face} rule.
     */
    private static DefaultFontProvider fontProviderWith(Path fontsDir) throws IOException {
        DefaultFontProvider fontProvider = new DefaultFontProvider(true, true, false);
        List<Path> fontFiles;
        try (Stream<Path> files = Files.walk(fontsDir)) {
            fontFiles = files.filter(Files::isRegularFile)
                    .filter(p -> FONT_FILE.matcher(p.getFileName().toString()).matches())
                    .sorted()
                    .toList();
        }
        for (Path fontFile : fontFiles) {
            // Loaded from bytes rather than by path: iText keeps font files it opens by path locked
            // until the JVM exits, which on Windows stops you from editing or replacing them.
            if (!fontProvider.addFont(Files.readAllBytes(fontFile))) {
                LOGGER.warn("Skipped font {} (not a valid font, or already registered)", fontFile);
            }
        }
        return fontProvider;
    }
}
