package com.example.pdfgenerator;

import com.itextpdf.html2pdf.ConverterProperties;
import com.itextpdf.html2pdf.HtmlConverter;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Converts an HTML file, together with the CSS, images and fonts it references, into a PDF file
 * using iText pdfHTML.
 */
public final class HtmlToPdfConverter {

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

        ConverterProperties properties = new ConverterProperties();
        // Relative paths inside the HTML, such as <link href="styles.css"> or <img src="logo.png">,
        // are resolved against the folder that contains the HTML file.
        properties.setBaseUri(html.getParent().toUri().toString());

        try {
            HtmlConverter.convertToPdf(html.toFile(), pdf.toFile(), properties);
        } catch (IOException | RuntimeException e) {
            // Don't leave a half-written PDF behind.
            Files.deleteIfExists(pdf);
            throw e;
        }
    }
}
