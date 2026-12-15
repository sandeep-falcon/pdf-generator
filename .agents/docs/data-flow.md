# Data flow

Read this only when changing `pdf.cmd`, `scripts/pdf.ps1`, `App` argument handling, or error
handling. Function and argument details are in [cli-and-scripts.md](cli-and-scripts.md).

## Sequence

```mermaid
sequenceDiagram
    actor U as User / agent
    participant C as pdf.cmd
    participant S as pdf.ps1
    participant M as mvnw.cmd
    participant A as App (java -jar)
    participant H as HtmlToPdfConverter
    participant I as iText pdfHTML
    participant P as PdfInspector
    U->>C: .\pdf name [-Watch] [-NoOpen] [-Inspect] [-Text]
    C->>S: powershell.exe -NoProfile -ExecutionPolicy Bypass -File
    S->>S: 1. resolve HTML: path, templates\name, templates\name.html
    S->>S: check output\name.pdf is not locked
    S->>S: 2. Find-JavaHome (JDK 21+)
    alt 3. jar missing or older than pom.xml / src\main\**
        S->>M: -q -B -ntp package -DskipTests
    end
    S->>A: 4. html pdf
    A->>H: convert(html, pdf)
    H->>H: validate, mkdirs, base URI = HTML folder, fonts from assets\fonts
    H->>I: HtmlConverter.convertToPdf(html, pdf, properties)
    I-->>U: WARN/ERROR lines on the console (slf4j-simple)
    A-->>U: "PDF created: <path>", exit 0
    opt 5. -Inspect or -Text
        S->>A: --inspect pdf [--text]
        A->>P: inspect(pdf, includeText)
        A-->>U: "Page n/N  fonts=...  images=k" (+ text)
    end
    opt 6. without -NoOpen
        S->>U: Invoke-Item pdf (default viewer)
    end
    opt 7. -Watch
        S->>A: --watch html pdf [--inspect|--text]
        A-->>U: "Watching ..." (PDF is current, so no conversion yet)
        loop every 500 ms until Ctrl+C
            A->>A: DocumentWatcher.poll(): HTML + assets\** changed, then quiet for one poll?
            A->>H: convert(html, pdf), then the report when asked
            A-->>U: "HH:mm:ss Changed: ...", "HH:mm:ss PDF created: ..." or "... Conversion failed: ..."
        end
    end
```

`.\pdf -All [-Inspect] [-Text]` takes every `templates\*.html` (sorted by name) in step 1, checks
every PDF for a lock, then runs steps 4 and 5 once per document. It skips a locked or failed
document and goes on, prints `Converted <n> of <total> documents into <output dir>` and the failed
names, and never opens a PDF.

## Data that moves

| Data | From | To |
|------|------|----|
| HTML + `<style>` | `templates/<name>.html` | pdfHTML parser |
| Images | `templates/assets/images/...` via relative `src` | pdfHTML resource resolver (base URI) |
| Fonts | every `.ttf`/`.otf` under `templates/assets/fonts` | `DefaultFontProvider`, as bytes |
| PDF | pdfHTML | `output/<name>.pdf` (or the second CLI argument) |
| Report | `PdfInspector` | stdout, formatted by `App.formatReport` |

## Failure paths

| Where | Condition | Message | Exit |
|-------|-----------|---------|------|
| `pdf.ps1` | no argument | usage + document list | 2 |
| `pdf.ps1` | a document and `-All` together | `ERROR: Give either a document or -All, not both.` + usage | 2 |
| `pdf.ps1` | `-Watch` and `-All` together | `ERROR: -Watch works with one document, not with -All.` + usage | 2 |
| `pdf.ps1` | `-All` and no `templates\*.html` | `ERROR: There are no .html files in <templates>.` | 1 |
| `pdf.ps1` | `-All` and one or more documents locked or failed | the usual messages for each, then `Converted <n> of <total> ...` and `Failed:` with their names; the others are still converted | 1 |
| `pdf.ps1` | document not found | `ERROR: Can't find '<doc>' (looked in the current folder and in templates\).` + usage | 1 |
| `pdf.ps1` | output PDF open in a locking viewer | `ERROR: <pdf> is open in another program. Close it and run the command again.` | 1 |
| `pdf.ps1` | no JDK 21+ | `ERROR: Java 21 or newer was not found. Install it with: winget install ...` | 1 |
| `pdf.ps1` | Maven build fails | `ERROR: Build failed. See the messages above.` | 1 |
| `App` | wrong argument count | usage on stdout | 2 |
| `App --watch` | HTML missing, or output equals input | `Watch failed: HTML file not found: <path>` / `Watch failed: Output path must differ ...` (stderr) | 1 |
| `DocumentWatcher` | conversion fails while watching (locked PDF, missing HTML, iText error) | `HH:mm:ss Conversion failed: <message>` (stderr), once per change; watching goes on | none |
| `DocumentWatcher` | report fails while watching | `HH:mm:ss Inspection failed: <message>` (stderr); watching goes on | none |
| `HtmlToPdfConverter` | HTML missing | `Conversion failed: HTML file not found: <path>` (stderr) | 1 |
| `HtmlToPdfConverter` | output path equals input | `Conversion failed: Output path must differ from the input HTML file: <path>` | 1 |
| pdfHTML | I/O or runtime error | `Conversion failed: <message>`, partial PDF deleted | 1 |
| pdfHTML | missing image, bad CSS, odd table | `WARN`/`ERROR <Class> - ...` on the console, PDF still written | 0 |
| `PdfInspector` | PDF missing or unreadable | `Inspection failed: PDF file not found: <path>` | 1 |

The macOS/Linux `pdf` script has the same rows except the locked-viewer one, with `templates/` and a
`brew install --cask temurin` hint on macOS. It adds two rows of its own, both with usage and exit 2:
`ERROR: Unknown option '<arg>'.` and `ERROR: Only one document can be converted at a time.`
([details](cli-and-scripts.md#pdf-macos-and-linux)).

`pdf.ps1` passes the Java exit code through. Console warnings don't change the exit code, so a run
can exit 0 and still be wrong. [pdf-verification](../skills/pdf-verification/SKILL.md) covers how to
read them.
