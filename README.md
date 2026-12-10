# pdf-generator

Convert single-file HTML templates into PDF documents with one command.

Each template is one `.html` file with its CSS in a `<style>` block. Images and fonts live in an `assets`
folder next to it. The converter is a small Java command-line tool built on
[iText pdfHTML](https://itextpdf.com/products/convert-html-css-to-pdf-pdfhtml) (Maven artifact
`com.itextpdf:html2pdf`).

## Table of contents

- [Features](#features)
- [Tech stack](#tech-stack)
- [Prerequisites](#prerequisites)
- [Quick start](#quick-start)
- [Usage](#usage)
- [Writing templates](#writing-templates)
- [Using the converter from Java](#using-the-converter-from-java)
- [Project structure](#project-structure)
- [Troubleshooting](#troubleshooting)
- [License](#license)
- [For AI agents](#for-ai-agents)

## Features

- **One command:** `.\pdf <document>` finds the template, builds the converter if needed, writes the PDF and
  opens it.
- **Fonts without setup:** every `.ttf`/`.otf` file in `templates/assets/fonts` is registered automatically.
- **PDF inspection:** list the fonts, image count and text of each page, without opening a viewer.
- **All at once:** `.\pdf -All` converts every template in one run, which is handy after a CSS or
  font change.
- **Cross-platform:** works on Windows, macOS and Linux.
- **No Maven install:** the Maven Wrapper downloads Maven on first use.

## Tech stack

| Component | Version | Notes |
|-----------|---------|-------|
| Java | 21 (compile target) | Built and tested on Temurin JDK 25 |
| iText pdfHTML (`html2pdf`) | 6.3.4 | HTML to PDF engine |
| iText Core | 9.8.1 | Security patch, pinned over the 9.8.0 that pdfHTML 6.3.4 declares |
| Maven | 3.10.2 | Included as the Maven Wrapper (`mvnw`) |

## Prerequisites

- **JDK 21 or newer.** Check with `java -version`. On a Mac: `brew install --cask temurin`.
- **Maven is not needed.** `mvnw.cmd` (Windows) or `./mvnw` (macOS/Linux) downloads it on first use.

## Quick start

**Windows (PowerShell)**

```powershell
cd d:\LEARNING\pdf-generator
.\pdf kvb_retail_honour_end_page
```

**macOS / Linux**

```sh
cd ~/path/to/pdf-generator
./pdf kvb_retail_honour_end_page
```

The PDF is written to `output/kvb_retail_honour_end_page.pdf` and opens automatically. The first run builds
the converter, which takes about a minute.

## Usage

### Command reference

Use `.\pdf` on Windows and `./pdf` on macOS/Linux. The flags are the same on both.

| Command | Result |
|---------|--------|
| `.\pdf` | Shows usage and the list of documents in `templates\` |
| `.\pdf invoice` | Converts `templates\invoice.html` (the `.html` extension is optional) |
| `.\pdf templates\invoice.html` | Converts the HTML file at that path |
| `.\pdf invoice -NoOpen` | Converts without opening the PDF afterwards |
| `.\pdf invoice -NoOpen -Inspect` | Also prints each page's fonts and image count |
| `.\pdf invoice -NoOpen -Text` | Same as `-Inspect`, plus the text of each page |
| `.\pdf -All` | Converts every document in `templates\` and opens none. Add `-Inspect` or `-Text` to check each one |

With `-All`, a document that fails (or whose PDF is open in a viewer that locks it) is skipped, and the
others are still converted. The run ends with `Converted <n> of <total> documents`, lists the failed
names, and exits with `1` if any failed.

### What the command does

1. Finds the HTML file, either by name in `templates\` or by path.
2. Finds Java 21+, even if the terminal was opened before Java was installed.
3. Builds the converter if it is missing or the Java code changed.
4. Writes the PDF to `output\<name>.pdf`.
5. With `-Inspect` or `-Text`, prints what the PDF contains (see [Inspect a PDF](#inspect-a-pdf)).
6. Opens the PDF.

The logic lives in [`scripts/pdf.ps1`](scripts/pdf.ps1). [`pdf.cmd`](pdf.cmd) runs it, so it works even
where PowerShell scripts are blocked. On macOS/Linux the logic lives in the [`pdf`](pdf) shell script.

### Build manually

Run this once, and again after changing Java code:

```powershell
.\mvnw.cmd package
```

It compiles the code, runs the tests and creates `target\pdf-generator.jar`, a single jar with all
dependencies included. Editing HTML, CSS, images or fonts does not need a rebuild.

### Convert manually

```powershell
# Writes output\kvb_retail_honour_end_page.pdf
java -jar target\pdf-generator.jar templates\kvb_retail_honour_end_page.html

# Writes to a path you choose
java -jar target\pdf-generator.jar templates\invoice.html D:\somewhere\invoice.pdf
```

### Inspect a PDF

`--inspect` reads a PDF back and prints one line per page with its fonts and number of images (SVG images
count too). Add `--text` to also print each page's text.

```powershell
java -jar target\pdf-generator.jar --inspect output\invoice.pdf
# Page 1/1  fonts=Arial-BoldMT,ArialMT  images=1

java -jar target\pdf-generator.jar --inspect output\invoice.pdf --text
```

### Exit codes

| Code | Meaning |
|------|---------|
| `0` | Success |
| `1` | Conversion failed, or the PDF to inspect could not be read |
| `2` | Wrong arguments |

## Writing templates

### Folder layout

```
templates/
├── invoice.html                         one file: HTML + CSS in <style>
├── kvb_corporate_consolidated_complete.html
├── kvb_corporate_individual.html
├── kvb_retail_alturas_end_page.html     retail end pages: same content,
├── kvb_retail_eternis_end_page.html     only the page 3 background image differs
├── kvb_retail_honour_end_page.html
├── kvb_retail_oura_end_page.html
├── kvb_retail_platinum_end_page.html
├── kvb_retail_samara_end_page.html
└── assets/
    ├── fonts/                           .ttf/.otf files, loaded automatically
    │   ├── ARIAL.TTF
    │   └── ARIALBD.TTF
    └── images/
        ├── jana_individual/
        ├── kvb_individual/
        └── logo.svg
output/                                  generated PDFs (not tracked by git)
```

To add a document, put its `.html` file in `templates/` and its images and fonts under `templates/assets/`.

### Images

Paths are relative to the HTML file's folder:

```html
<img src="assets/images/kvb_individual/signature.jpg" alt="Signature">
```

### Fonts

Every `.ttf`/`.otf` file in `assets/fonts` is registered automatically, so `font-family: "Arial"` works
without an `@font-face` rule. iText picks the bold or italic file from `font-weight` and `font-style`.

Each style needs its own file. For example, italic Arial needs `ARIALI.TTF`; without it, italic text prints
upright.

Add an `@font-face` rule only if you want a browser to show the same font when you open the HTML:

```css
@font-face {
    font-family: "Arial";
    src: url('assets/fonts/ARIAL.TTF') format('truetype');
}
```

### Paths to avoid

| Path | Problem | Use instead |
|------|---------|-------------|
| `classpath:/static/...` | A Spring Boot feature; iText cannot load it | `assets/...` |
| `url('https://...')` web fonts | Slows every conversion and fails without internet | A file in `assets/fonts` |

The KVB retail end pages are the exception: they keep the production rule
`src: local('Arial'), url('https://fonts.cdnfonts.com/...')`. `local('Arial')` matches the font from
`assets/fonts`, so they still convert cleanly.

### HTML and CSS guidelines

pdfHTML has its own layout engine and does not run a browser.

- **No JavaScript.** Scripts are not executed, so all content must already be in the HTML.
- **Placeholders print as-is.** `${customerName}` or `<#list>` (FreeMarker) appear in the PDF as text. Fill
  them in before converting.
- **Page setup uses CSS Paged Media:**
  - Page size and margins: `@page { size: A4; margin: 20mm; }`
  - Page numbers: `counter(page)` / `counter(pages)` inside `@bottom-right { ... }`
  - Page breaks: `page-break-before: always`

  See the `<style>` block in [`templates/invoice.html`](templates/invoice.html) for an example.
- **Supported CSS:** most of CSS 2.1 and common CSS3, including flexbox and grid. See iText's list of
  [supported and unsupported features](https://kb.itextpdf.com/itext/what-features-are-supported-or-unsupported-in-pdfh).
- **Problems show up in the console.** For example, `ERROR ResourceResolver - Unable to load image ...` names
  the path it could not find. Set the log level in
  [`src/main/resources/simplelogger.properties`](src/main/resources/simplelogger.properties).

## Using the converter from Java

```java
new HtmlToPdfConverter().convert(Path.of("templates/invoice.html"), Path.of("output/invoice.pdf"));
```

See [`HtmlToPdfConverter.java`](src/main/java/dev/pdfgenerator/HtmlToPdfConverter.java).

## Project structure

```
pdf-generator/
├── pdf.cmd                         Windows command: .\pdf <document>
├── pdf                             macOS/Linux command: ./pdf <document>
├── .github/workflows/build.yml     CI: build, test and convert every template on Windows, macOS, Linux
├── scripts/
│   └── pdf.ps1                     What pdf.cmd runs
├── pom.xml                         Maven build: dependencies and runnable-jar setup
├── mvnw, mvnw.cmd                  Maven Wrapper
├── .editorconfig, .gitattributes   Editor settings and line-ending rules
├── src/
│   ├── main/java/dev/pdfgenerator/
│   │   ├── App.java                Command-line entry point
│   │   ├── HtmlToPdfConverter.java HTML to PDF conversion with iText pdfHTML
│   │   └── PdfInspector.java       Reads a PDF back: pages, fonts, images, text (--inspect)
│   ├── main/resources/
│   │   └── simplelogger.properties Log level for iText messages
│   └── test/java/...               Tests that convert HTML and read the PDF back
├── templates/                      HTML templates and their assets folder
└── output/                         Generated PDFs
```

## Troubleshooting

| Problem | Cause | Fix |
|---------|-------|-----|
| `pdf` is not recognized | PowerShell does not run files from the current folder without a prefix | Type `.\pdf`, not `pdf` |
| Command not found from another folder | `.\pdf` only works inside the project folder | Use the full path: `d:\LEARNING\pdf-generator\pdf.cmd <document>` |
| You don't know the document name | - | Run `.\pdf` on its own to list the documents in `templates\` |
| The command asks you to close the PDF | A viewer that locks files (such as Adobe Reader) has the PDF open | Close the PDF and run the command again |
| `.\pdf` fails on macOS/Linux | The shell reads `.\pdf` as `.pdf` | Use `./pdf` |
| `permission denied` on macOS/Linux | The script is not executable | Run `chmod +x pdf` once |
| Italic text prints upright | The italic font file is missing | Add the italic file (for Arial, `ARIALI.TTF`) to `assets/fonts` |
| `ERROR ResourceResolver - Unable to load image ...` | Wrong path or file name, or a `classpath:` path | Use an `assets/...` path relative to the HTML and check the file name on disk |
| `${...}` or `<#...>` text in the PDF | FreeMarker placeholders are not filled in by this tool | Fill them in before converting |
| `sun.misc.Unsafe::invokeCleaner` warning | iText's own code, on JDK 24+, when tests or `--inspect` read PDFs | Safe to ignore; it does not affect output. `.\pdf -Inspect` hides it with `--sun-misc-unsafe-memory-access=allow` |

## License

iText is dual-licensed under AGPL-3.0 or a commercial license. AGPL is fine for learning and open-source
projects. If you ship closed-source software or a service that uses it, you need a
[commercial license](https://itextpdf.com/how-buy).

## For AI agents

Start at [`AGENTS.md`](AGENTS.md). The developer guide is in [`.agents/docs`](.agents/docs/index.md).
