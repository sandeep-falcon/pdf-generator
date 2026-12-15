# Conventions

## File layout

```
templates/<template>.html                  one document: HTML + CSS in one <style> block
templates/assets/fonts/*.ttf|*.otf         registered automatically, one file per weight/style
templates/assets/images/<bank>_<group>/    images for one bank's templates
templates/assets/images/<file>             shared images (logo.svg)
output/<template>.pdf                      generated, ignored by git
```

Never put templates or assets anywhere else; the converter only resolves paths relative to the HTML
file, and production expects the same layout.

## Naming

- Templates: lower snake case, `<bank>_<segment>_<variant>[_<part>].html`. Existing: 
  `kvb_corporate_individual`, `kvb_corporate_consolidated_complete`,
  `kvb_retail_<variant>_end_page` (`honour`, `alturas`, `eternis`, `oura`, `platinum`, `samara`),
  `kvb_retail_honour_statement`.
  `invoice.html` is the generic demo and has no bank prefix.
- Image folders: `<bank>_individual` today (`kvb_individual`, `jana_individual`), shared by every
  template of that bank.
- Image files: lower snake case with the bank prefix where it exists (`kvb_retail_footer.jpg`). Keep
  the real extension; check it on disk, because templates have referenced `.png` for `.jpg` files.
- Fonts: keep vendor file names (`ARIAL.TTF`, `ARIALBD.TTF`, italic would be `ARIALI.TTF`).
- Template and image names are fixed by the production Spring Boot project, which uses the same
  files. Don't rename them, even the odd ones, unless the user changes production too: the
  `*_individual` folders also hold corporate images, `signature.jpg` has no bank prefix, `repayement_banner.jpg` is misspelt, and
  `clou_banner.jpg` is an unclear name.
- Java: package `dev.pdfgenerator`, the same as the Maven groupId. Classes in PascalCase,
  constants in UPPER_SNAKE_CASE, test methods describe the behaviour in camelCase.
- PowerShell functions use an approved verb in Verb-Noun form (`Get-Verb` lists them), e.g.
  `Find-JavaHome`, `Stop-WithError`.

## Cross-platform

The project is built for Windows, macOS and Linux equally. Every change must work on all three.

- Launchers: `pdf.cmd` → `scripts/pdf.ps1` on Windows, `pdf` (POSIX `sh`) on macOS and Linux. Change
  both together, with the same flags, messages and exit codes. Only genuinely platform-specific steps
  differ (locked-file check, the PDF opener, Java search paths)
  ([cli-and-scripts.md](cli-and-scripts.md#pdf-macos-and-linux)).
- Java: build paths with `Path.of`/`resolve`; never hard-code `\` or `/` separators, drive letters
  or absolute machine paths. Don't shell out to platform commands. Read and write files as UTF-8
  explicitly.
- File names are case-sensitive on Linux: references in templates must match the on-disk name
  exactly (`assets/fonts/ARIAL.TTF`, not `arial.ttf`).
- Tests use `@TempDir` and relative paths only, so they pass on every platform.
- Line endings follow `.gitattributes`. A new shell script gets an `eol=lf` line, a new `.cmd` stays
  CRLF.
- README and docs give the command for both shells (`.\pdf` / `./pdf`, `.\mvnw.cmd` / `./mvnw`).
- On a Windows machine, macOS and Linux behaviour can only be partly checked (Git Bash runs `pdf`).
  Report what was not verified.

## Repository files

- `.gitattributes`: `* text=auto` stores text with LF; `*.cmd` stays CRLF, `mvnw` stays LF; fonts,
  images and PDFs are `binary`. Add new binary asset types there.
- `.editorconfig`: UTF-8, 4-space indentation everywhere. Trailing-whitespace trimming and a final
  newline only for `*.java`, `*.xml`, `*.ps1` and `*.properties`; templates and Markdown are
  excluded so saving them doesn't touch lines nobody edited.

## HTML and CSS style

- 4-space indentation, `<style>` inside `<head>`, `<meta http-equiv="content-type" content="text/html; charset=UTF-8"/>`.
- Mark pages with `<!-- Main Page -->` / `<!-- Final Page N/M -->` above each `<div class="page">`.
- CSS comments say why, e.g. `/* Margin boxes do not inherit styles from <body> ... */`.
- New content follows the same file's existing classes and inline styles. Don't introduce classes the
  file's existing tables don't use. Details: [html-templates.md#house-style](html-templates.md#house-style).
- Never touch FreeMarker syntax ([html-templates.md#freemarker-placeholders](html-templates.md#freemarker-placeholders)).

## Java style

- Java 21 features are fine (records, text blocks, `List.copyOf`, `Stream.toList`).
- `final` classes; private constructor for static-only classes.
- Package-private for anything tests need; public only for the library API (`convert`, `inspect`).
- Javadoc on every class and non-trivial method; explain why, not what. Comments state the reason for
  non-obvious code (see the font-bytes comment in `HtmlToPdfConverter`).
- Catch `IOException | RuntimeException` at the CLI boundary only; library code throws.
- No new dependencies without a reason in the change description.

## Change hygiene

- A change that users can see (command, flag, folder, behaviour) updates `README.md` in the same change.
- A change that agents need to know updates `.agents/` through
  [docs-maintenance](../skills/docs-maintenance/SKILL.md).
- Don't refactor or reformat code you weren't asked to change.
- The user edits `templates/` between requests and may have uncommitted changes there. Re-read a file
  before editing it and never revert their changes.
