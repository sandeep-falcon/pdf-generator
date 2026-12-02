# pdf-generator

Converts an HTML file, along with the CSS, images, and fonts it links to, into a PDF using
[iText pdfHTML](https://itextpdf.com/products/convert-html-css-to-pdf-pdfhtml) (Maven artifact `com.itextpdf:html2pdf`).

| Component | Version |
|-----------|---------|
| Java (compile target) | 21 (built and tested on Temurin JDK 25) |
| iText pdfHTML (`html2pdf`) | 6.3.4 |
| iText Core | 9.8.1 (security patch, pinned over the 9.8.0 that pdfHTML 6.3.4 declares) |
| Maven | 3.10.2 (included as the Maven Wrapper, `mvnw`) |

## Requirements

- JDK 21 or newer on `PATH` (`java -version`).
- You don't need to install Maven yourself: `mvnw.cmd` (Windows) or `./mvnw` (macOS/Linux) downloads it on first use.

## Build

```powershell
.\mvnw.cmd package
```

This compiles the code, runs the tests, and creates `target/pdf-generator.jar`, a single jar that
includes all dependencies.

## Convert an HTML file

```powershell
# Writes samples\invoice.pdf next to the HTML file
java -jar target\pdf-generator.jar samples\invoice.html

# Or choose the output path
java -jar target\pdf-generator.jar C:\path\to\page.html C:\path\to\output\page.pdf
```

Exit codes: `0` success, `1` conversion failed, `2` wrong arguments.

## Use it from Java code

```java
new HtmlToPdfConverter().convert(Path.of("page.html"), Path.of("page.pdf"));
```

The core of it is a single iText call ([`HtmlToPdfConverter.java`](src/main/java/com/example/pdfgenerator/HtmlToPdfConverter.java)):

```java
ConverterProperties properties = new ConverterProperties();
properties.setBaseUri(htmlFolder.toUri().toString()); // where relative links are resolved from
HtmlConverter.convertToPdf(htmlFile, pdfFile, properties);
```

## Writing HTML that converts well

pdfHTML is a layout engine of its own. It doesn't run a browser, so keep these points in mind:

- **Relative paths** (`<link href="styles.css">`, `<img src="logo.png">`) are resolved against the HTML file's folder.
- **JavaScript is not executed.** Content must already be in the HTML.
- **Page setup uses CSS Paged Media:** `@page { size: A4; margin: 20mm; }`, page numbers with
  `counter(page)` / `counter(pages)` in `@bottom-right { ... }`, and page breaks with `page-break-before: always`.
  See [`samples/styles.css`](samples/styles.css).
- **Fonts:** the built-in fonts are Helvetica, Times, and Courier, plus fonts bundled with pdfHTML (used
  as fallback for characters such as `₹`). For other fonts, add an `@font-face` rule that points to a local
  `.ttf`/`.otf` file.
- **Supported CSS:** most of CSS 2.1 and common CSS3, including flexbox and grid. iText keeps a list of
  [supported and unsupported features](https://kb.itextpdf.com/itext/what-features-are-supported-or-unsupported-in-pdfh).
- **Problems show up as warnings** in the console, for example an image that can't be found. You can set the
  log level in [`src/main/resources/simplelogger.properties`](src/main/resources/simplelogger.properties).

## Project layout

```
pom.xml                                   Maven build: dependencies and the runnable-jar setup
src/main/java/com/example/pdfgenerator/
    App.java                              Command-line entry point
    HtmlToPdfConverter.java               HTML -> PDF conversion with iText pdfHTML
src/main/resources/simplelogger.properties  Log level for iText messages
src/test/java/...                         Tests that convert HTML and read the PDF back
samples/                                  Example invoice (HTML + CSS + SVG logo)
```

## Notes

- **License:** iText is dual-licensed under AGPL-3.0 or a commercial license. AGPL is fine for learning and
  open-source projects. If you ship closed-source software or a service that uses it, you need a
  [commercial license](https://itextpdf.com/how-buy).
- **JDK 24+ warning during tests:** a `sun.misc.Unsafe::invokeCleaner` warning appears when the tests *read*
  PDFs. It comes from iText's own code, has no effect on the output, and does not show up during conversion.
