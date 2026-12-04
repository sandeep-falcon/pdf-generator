---
name: pdf-verification
description: Convert a template and check the PDF (pages, fonts, images, text, console warnings) for a pass/fail verdict. Use after any template, asset, CSS or converter change.
---

# PDF verification

## When to use

After any change to a template, asset, CSS or converter code, or when asked "is this PDF right?".
Fixing what you find is [pdf-layout-fix](../pdf-layout-fix/SKILL.md).

## Inputs

- Template name (base name in `templates/`, e.g. `kvb_retail_honour_end_page`).
- Its catalogue row: expected pages, images per page, known warnings
  ([html-templates.md#template-catalogue](../../docs/html-templates.md#template-catalogue)).
- For a changed template: what should differ (one more page, new image, new text).

## Steps

1. Convert and inspect, from the repo root, with stdin closed:
   ```
   cmd /c "pdf.cmd <name> -NoOpen -Inspect < NUL > %TEMP%\pdfcheck.log 2>&1"
   ```
   Then read `%TEMP%\pdfcheck.log`. Use `-Text` instead of `-Inspect` when you need to check wording.
2. Check the console lines before `PDF created:`:

   | Line | Meaning | Verdict |
   |------|---------|---------|
   | none | clean | pass |
   | `WARN TableRenderer - Last row is not completed ...` | row with fewer cells than columns | pass only if the catalogue lists the same count for this template |
   | `ERROR ResourceResolver - Unable to load image ...` | wrong `src` path or extension | fail |
   | `WARN ... font` / `Skipped font ...` | bad font file or `font-family` mismatch | fail |
   | `ERROR ...` anything else, or `Conversion failed:` | broken input | fail |
   | `WARNING: ... sun.misc.Unsafe` | JDK 24+ notice from iText reading a PDF | ignore |

3. Check the inspect lines (`Page n/N  fonts=...  images=k`):
   - Page count `N` equals the catalogue, or the change explains the difference.
   - Fonts are only `ArialMT` and `Arial-BoldMT`. `Helvetica`, `Times-Roman` or other names mean a
     `font-family` fell back. `fonts=(none)` on a page means it is blank: fail unless intended.
   - Images per page equal the catalogue. Fewer means an image failed to load or moved page.
4. With `-Text`: required wording is present on the right page. Literal `${...}` and `<#...>` text
   is expected in KVB templates and is not a failure.
5. Visual checks (overlap, cut-off, alignment) can't be read from inspect output. If the task is
   visual, render pages to PNG and look at them:
   ```
   cd $env:TEMP; npx -y pdf-to-img@latest --scale 1 d:\LEARNING\pdf-generator\output\<name>.pdf
   ```
   It writes `<name>-N.png` per page; open them with the file-read tool. Match pages by file name.
6. Edited a template with siblings (Eternis ↔ Honour, corporate individual ↔ consolidated)? Repeat
   steps 1–3 for the sibling if the change was shared.

## Verdict

Report: template, `exit` result, warnings vs baseline, page count, fonts, images per page, text
checks, visual check done or not. Pass only if every check passed. Say which checks you skipped.

## Update docs

If pages, images or known warnings changed on purpose, run
[docs-maintenance](../docs-maintenance/SKILL.md) (row "Edited template").

## Done when

- Every step above produced a result, and the verdict states pass or fail with reasons.
- docs-maintenance step done, or no row in the impact map applies.

## Read more

- Inspect output format: [cli-and-scripts.md#inspect-output](../../docs/cli-and-scripts.md#inspect-output)
- Warning causes: [styling.md#known-pitfalls](../../docs/styling.md#known-pitfalls)
