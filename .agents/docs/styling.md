# Styling for pdfHTML

pdfHTML has its own layout engine. It is not a browser: no JavaScript, and some CSS behaves
differently. "Verified" below means seen in a conversion in this repo; "documented" means it comes
from CSS or iText documentation and was not separately tested here.

## Page setup

- Page size: `@page { size: A4; }`. A4 is 595 × 842 pt.
- Default page margins are 36 pt (0.5 in) on every side when `@page` sets none (verified). The A4
  content area is then 523 pt ≈ 697 px wide.
- Corporate templates set only `margin-top: 200px` to make room for the running banner; the other
  sides keep 36 pt. The invoice sets `margin: 20mm 15mm 25mm 15mm`.
- Margin boxes: `@top-center`, `@bottom-right`, etc. inside `@page`. They don't inherit `body`
  styles, so set `font-family` and `font-size` in the margin box itself (documented; done in
  `invoice.html`).
- Page numbers: `content: "Page " counter(page) " of " counter(pages);` (verified: `Page 1 of 1`).
- Repeating header: `#id { position: running(name) }` plus `@top-center { content: element(name) }`
  (verified: the corporate banner is on every page).

## Page breaks

- `.page { page-break-before: always }` starts each `div.page` on a new page. The first `.page` does not
  produce a blank page (verified: page count = number of `.page` divs).
- `page-break-inside: avoid` on `tr` keeps a table row on one page (used on `.transactions-table`).
- `page-break-after`, `break-before`/`break-after` exist too (documented); the templates use the
  `page-break-*` forms, so stay with those for consistency.

## Units and widths

- `1px = 0.75pt` (CSS 96 dpi). `794px` = 595.5 pt = A4 width.
- KVB templates set `body { width: 794px }`, wider than the 697 px content area. In a test,
  right-aligned text in such a body ended at the content edge (x = 559 pt), so pdfHTML fits the body
  to the content area (verified). Keep `794px`; templates are tuned with it.
- Percent widths are relative to the containing block. Columns built with `display: inline-block`
  need widths plus horizontal margins and padding below 100%, because the whitespace between the
  inline-blocks also takes room; otherwise the last column wraps to the next line (documented CSS).

## Fonts

- Every `.ttf`/`.otf` under `assets/fonts` is registered automatically, so `font-family: "Arial"`
  works without `@font-face`. `@font-face` with `url('assets/fonts/...')` also works and makes the
  browser preview match; KVB templates use it.
- Each weight and style needs its own file. Only regular and bold Arial exist, so `font-style:
  italic` prints upright (verified: the invoice's italic note uses `ArialMT`).
- Expected fonts in `--inspect`: `ArialMT`, `Arial-BoldMT`. Anything else (`Helvetica`, `Times-Roman`,
  `NotoSans...`) means a `font-family` didn't match and a fallback was used.
- Not allowed: web fonts (`url('https://...')`, slow and fail offline), `classpath:` URLs (iText can't
  load them), system fonts (the font provider excludes them).
- Exception: the retail end pages keep the production rule `src: local('Arial'), url('https://...ARIAL.woff')`
  at the user's request. Locally it converts with no warnings and embeds `ArialMT`/`Arial-BoldMT`, so
  `local('Arial')` matches the registered file (verified). Whether the CDN is ever fetched was not tested.

## CSS that works here (verified in these templates)

`display: flex` with `justify-content`/`align-items` (invoice), `display: inline-block` columns with
`vertical-align: top`, `border-collapse: collapse`, `border-radius` on bordered containers, `rowspan`
and `colspan`, `<colgroup>` widths, `table-layout: fixed`, `white-space: nowrap` on table cells (the
auto-sized column widens to fit), `position: relative`/`absolute` with `top`/`left`/`bottom`/`right`
and `z-index`, `nth-child` selectors, background colours on rows and cells, SVG `<img>`.

The iText feature list:
[What features are supported or unsupported in pdfHTML](https://kb.itextpdf.com/itext/what-features-are-supported-or-unsupported-in-pdfh).
For any property not listed here, test it with a small HTML file before using it in a template.

## Known pitfalls

| # | Symptom | Cause | Fix | Status |
|---|---------|-------|-----|--------|
| P1 | Signature or block lands in the wrong place, overlaps text, or sits outside the bordered box | `position: absolute` with no positioned ancestor is placed against the page, not the content. Retail end pages do this (`.signature { bottom: 310px }` in Honour), so the offset must be re-tuned whenever content above it changes. | Small change: re-tune `bottom`. Robust: lay out as `inline-block` columns in normal flow, like `.gst-signature-row` in the corporate templates. | verified |
| P2 | Text next to a table is cut off at the page bottom | An absolute block positioned relative to a container whose table splits across pages stays pinned to the table's start. | Move the block to its own page or into normal flow (P1 fix). | verified |
| P3 | Wide gaps between words in narrow columns | `text-align: justify` | Use left alignment. | verified |
| P4 | Italic text prints upright | No italic font file | Add `ARIALI.TTF` to `assets/fonts`, or don't use italics. | verified |
| P5 | `WARN TableRenderer - Last row is not completed` | A row has fewer cells than the table's columns. In corporate templates this comes from unrendered FreeMarker in `.transactions-table` (baseline). | Only fix new occurrences: give every row the full cell count or matching `colspan`. | verified |
| P6 | `ERROR ResourceResolver - Unable to load image ...` / image missing | Wrong path or extension; `classpath:` path | Use `assets/...` relative to the HTML; check the real file name on disk. | documented in README |
| P7 | Last inline-block column drops below the others | Widths + margins + whitespace ≥ 100% | Reduce a width by a few percent or remove whitespace between the elements. | documented |
| P8 | Too much space around a table | `.list-table` has `margin-top/bottom: 8px` | Inline `margin-top: 2px; margin-bottom: 2px` on that table. | verified |
| P9 | Overlay text not above the background image | Missing stacking | `.static-info-container-2` uses `position: absolute` + `z-index: 2` after the `<img>`. | verified |
| P10 | `<li>` directly inside `<li>` (corporate individual) | Invalid HTML kept from the source | Renders today; when editing that area, prefer a `div` wrapper as in Honour, and re-verify. | verified |
| P11 | `object-fit: cover` seems to do nothing | It only matters when width and height are both set; the templates set only `width: 100%` | Leave it; set an explicit height if cropping is needed, then test. | documented |
| P12 | Page fits locally but overflows in production | Production replaces placeholders with real, longer values and real transaction lists | Leave room; don't tune a page to the exact length of `${...}` text. | documented |
