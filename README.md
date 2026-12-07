# pdf-generator

Converts single-file HTML documents (HTML with its CSS in a `<style>` block) into PDFs using
[iText pdfHTML](https://itextpdf.com/products/convert-html-css-to-pdf-pdfhtml) (Maven artifact `com.itextpdf:html2pdf`).
Images and fonts come from an `assets` folder next to the HTML files.

| Component | Version |
|-----------|---------|
| Java (compile target) | 21 (built and tested on Temurin JDK 25) |
| iText pdfHTML (`html2pdf`) | 6.3.4 |
| iText Core | 9.8.1 (security patch, pinned over the 9.8.0 that pdfHTML 6.3.4 declares) |
| Maven | 3.10.2 (included as the Maven Wrapper, `mvnw`) |

## Folder layout for your documents

```
templates/
    invoice.html                        one file: HTML + CSS in <style>
    kvb_retail_honour_end_page.html
    assets/
        fonts/                          .ttf/.otf files, loaded automatically
            ARIAL.TTF
            ARIALBD.TTF
        images/
            kvb_individual/...
            jana_individual/...
            logo.svg
output/                                 generated PDFs (not tracked by git)
```

Add a new document by putting its `.html` file in `templates/` and its images and fonts under `templates/assets/`.

## Generate a PDF (one command)

**1. Open a terminal and go to the project folder:**

```powershell
cd d:\LEARNING\pdf-generator
```

**2. Run the command with the document name:**

```powershell
.\pdf kvb_retail_honour_end_page
```

The PDF is created in `output\` and opens automatically.

**Other ways to run it:**

```powershell
.\pdf kvb_retail_honour_end_page        # a file in templates\ (.html is optional)
.\pdf templates\invoice.html            # or a path to any HTML file
.\pdf invoice -NoOpen                   # don't open the PDF afterwards
.\pdf invoice -NoOpen -Inspect          # also print each page's fonts and image count
.\pdf invoice -NoOpen -Text             # same, plus the text of each page
.\pdf                                   # usage, and the list of documents in templates\
```

The command takes care of every step:

1. Finds the HTML file, either by name in `templates\` or by path.
2. Finds Java 21+, even if the terminal was opened before Java was installed.
3. Builds the converter if it's missing or the Java code changed. The first build takes a minute.
4. Writes the PDF to `output\<name>.pdf`.
5. With `-Inspect` or `-Text`, prints what the PDF contains (see [Check a PDF](#check-a-pdf)).
6. Opens the PDF.

**Common mistakes:**

- **Typing `pdf` without `.\`:** in PowerShell you must type `.\pdf`. Without the `.\` prefix, PowerShell won't
  run a file from the current folder.
- **Running it from another folder:** if you're somewhere else, use the full path:
  ```powershell
  d:\LEARNING\pdf-generator\pdf.cmd kvb_retail_honour_end_page
  ```
- **Not knowing the document name:** run `.\pdf` on its own to see the list of documents in `templates\`.

If the PDF is still open in a viewer that locks files (such as Adobe Reader), the command tells you to close it
first. The logic lives in [`scripts/pdf.ps1`](scripts/pdf.ps1). [`pdf.cmd`](pdf.cmd) runs it, so it works even
where PowerShell scripts are blocked.

**On macOS or Linux** use `./pdf` with a forward slash. `.\pdf` doesn't work there: the shell reads it
as `.pdf`. The flags are the same:

```sh
cd ~/path/to/pdf-generator
./pdf kvb_retail_honour_end_page
./pdf invoice -NoOpen -Inspect
```

It needs JDK 21+ (on a Mac: `brew install --cask temurin`). If you get `permission denied`, run
`chmod +x pdf` once. The logic lives in the [`pdf`](pdf) shell script.

The sections below cover the manual steps the command runs for you.

## Requirements

- JDK 21 or newer (`java -version`).
- You don't need to install Maven yourself: `mvnw.cmd` (Windows) or `./mvnw` (macOS/Linux) downloads it on first use.

## Build (once, and again after changing Java code)

```powershell
.\mvnw.cmd package
```

This compiles the code, runs the tests, and creates `target\pdf-generator.jar`, a single jar that
includes all dependencies. Editing HTML, CSS, images or fonts doesn't need a rebuild.

## Convert an HTML file

```powershell
# Writes output\kvb_retail_honour_end_page.pdf
java -jar target\pdf-generator.jar templates\kvb_retail_honour_end_page.html
start output\kvb_retail_honour_end_page.pdf

# Or choose the output path
java -jar target\pdf-generator.jar templates\invoice.html D:\somewhere\invoice.pdf
```

Exit codes: `0` success, `1` conversion failed, `2` wrong arguments.

## Check a PDF

`--inspect` reads a PDF back and prints one line per page with the fonts and the number of images
(SVG images count too). `--text` also prints each page's text.

```powershell
java -jar target\pdf-generator.jar --inspect output\invoice.pdf
# Page 1/1  fonts=Arial-BoldMT,ArialMT  images=1
java -jar target\pdf-generator.jar --inspect output\invoice.pdf --text
```

Exit codes are the same as for conversion: `1` if the PDF can't be read, `2` for wrong arguments.

## Referencing images and fonts in the HTML

Paths are relative to the HTML file's folder:

```html
<img src="assets/images/kvb_individual/signature.jpg" alt="Signature">
```

**Fonts:** every `.ttf`/`.otf` file in `assets/fonts` is registered automatically, so you can write
`font-family: "Arial"` without an `@font-face` rule. iText picks the bold or italic file based on
`font-weight`/`font-style`. Each style needs its own file. For example, italic Arial needs `ARIALI.TTF`; without
it, italic text prints upright. An `@font-face` rule also works if you want the HTML to show the same font
when you open it in a browser:

```css
@font-face {
    font-family: "Arial";
    src: url('assets/fonts/ARIAL.TTF') format('truetype');
}
```

**Paths that don't work:** iText can't load `classpath:/static/...` paths (that is a Spring Boot feature).
Use `assets/...` instead. Fonts downloaded from a website (`url('https://...')`) slow down every conversion
and fail without internet, so keep them in `assets/fonts`.

## Writing HTML that converts well

pdfHTML has its own layout engine and doesn't run a browser, so keep these points in mind:

- **JavaScript is not executed.** Content must already be in the HTML.
- **Template placeholders are printed as-is.** `${customerName}` or `<#list>` (FreeMarker) appear in the PDF
  as text. Fill them in before converting.
- **Page setup uses CSS Paged Media:** `@page { size: A4; margin: 20mm; }`, page numbers with
  `counter(page)` / `counter(pages)` in `@bottom-right { ... }`, and page breaks with `page-break-before: always`.
  See the `<style>` block in [`templates/invoice.html`](templates/invoice.html).
- **Supported CSS:** most of CSS 2.1 and common CSS3, including flexbox and grid. iText keeps a list of
  [supported and unsupported features](https://kb.itextpdf.com/itext/what-features-are-supported-or-unsupported-in-pdfh).
- **Problems show up in the console**, for example `ERROR ResourceResolver - Unable to load image ...` names the
  path it couldn't find. You can set the log level in
  [`src/main/resources/simplelogger.properties`](src/main/resources/simplelogger.properties).

## Use it from Java code

```java
new HtmlToPdfConverter().convert(Path.of("templates/invoice.html"), Path.of("output/invoice.pdf"));
```

See [`HtmlToPdfConverter.java`](src/main/java/dev/pdfgenerator/HtmlToPdfConverter.java).

## Project layout

```
pdf.cmd                                     One-step command: .\pdf <document>
scripts/pdf.ps1                             What pdf.cmd runs
pdf                                         Same command for macOS/Linux: ./pdf <document>
pom.xml                                     Maven build: dependencies and the runnable-jar setup
.editorconfig, .gitattributes               Editor settings and line-ending rules for every IDE and git
src/main/java/dev/pdfgenerator/
    App.java                                Command-line entry point
    HtmlToPdfConverter.java                 HTML -> PDF conversion with iText pdfHTML
    PdfInspector.java                       Reads a PDF back: pages, fonts, images, text (--inspect)
src/main/resources/simplelogger.properties  Log level for iText messages
src/test/java/...                           Tests that convert HTML and read the PDF back
templates/                                  Your HTML templates and their assets folder
output/                                     Generated PDFs
```

## Notes

- **License:** iText is dual-licensed under AGPL-3.0 or a commercial license. AGPL is fine for learning and
  open-source projects. If you ship closed-source software or a service that uses it, you need a
  [commercial license](https://itextpdf.com/how-buy).
- **JDK 24+ warning when reading PDFs:** a `sun.misc.Unsafe::invokeCleaner` warning appears when the tests or
  `--inspect` *read* PDFs. It comes from iText's own code, has no effect on the output, and does not show up
  during conversion. `.\pdf -Inspect` hides it with `--sun-misc-unsafe-memory-access=allow` on Java 24+.
- **AI agents:** start at [`AGENTS.md`](AGENTS.md). The developer guide is in [`.agents/docs`](.agents/docs/index.md).
