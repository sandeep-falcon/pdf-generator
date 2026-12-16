# HTML templates

How to add or edit a template step by step is in
[html-template-development](../skills/html-template-development/SKILL.md). This file is the reference
it points to. CSS behaviour is in [styling.md](styling.md).

## Anatomy

Every template is one file: `<!DOCTYPE html>`, `<head>` with the charset meta and one `<style>` block,
then `<body>`. No external CSS, no JavaScript (pdfHTML doesn't run it).

KVB templates share this skeleton:

```css
@font-face { font-family: "Arial"; src: url('assets/fonts/ARIAL.TTF') format('truetype'); font-weight: normal; }
@font-face { font-family: "Arial"; src: url('assets/fonts/ARIALBD.TTF') format('truetype'); font-weight: bold; }
body  { font-family: "Arial", sans-serif; margin: 0 auto; padding: 0; width: 794px; } /* A4 width at 96 dpi */
.page { width: 100%; page-break-before: always; }   /* one div.page per PDF page */
```

Two KVB families:

| Family | Templates | Structure |
|--------|-----------|-----------|
| Corporate statement | `kvb_corporate_individual`, `kvb_corporate_consolidated_complete` | Repeating banner: `#repeating-image-header { position: running(imageHeader) }` + `@page { size: A4; margin-top: 200px; @top-center { content: element(imageHeader) } }`. The banner div sits in the first `.page` and carries `${currentDate}` (absolute, `bottom: 20px; left: 450px`). Main page: `inline-block` summary columns (`.user_details_container` 50%, `.payment_details_container` 44%, `.limits_container` 49%, `.account_details_container` 44%), account summary table, `.transactions-table` with `<#list transactionList>`. Final pages: nominee and reward tables, `.static-info-container` (rounded border) with `ul.static-info-list`, last page `.gst-signature-row` with `.gst-details` (55%) and `.signature` (43%) side by side as `inline-block`. |
| Retail end pages | `kvb_retail_<variant>_end_page` for `honour`, `alturas`, `eternis`, `oura`, `platinum`, `samara` | No header, no placeholders. Font: one CDN rule, `src: local('Arial'), url('https://fonts.cdnfonts.com/s/29105/ARIAL.woff') format('woff')`, kept as in production at the user's request (not the two local rules above). Text pages in bordered `.static-info-container`. Last page: full-width background `<img>`, then `.static-info-container-2` overlaid with `position: absolute; top: 30px; left: 40px` and `z-index: 2`, then `.signature` with `position: absolute; bottom: <N>px; right: -20px` (not inside any positioned parent). |

`kvb_retail_honour_statement` is the KVB retail statement (main pages, before the end pages). It uses
the same CDN font rule as the retail end pages, puts `kvb_retail_footer.jpg` in `@page { @bottom-center }`,
and has FreeMarker placeholders and `<#list>` blocks. In ACCOUNT DETAILS the account table and
`kvb_retail_home_loan.jpg` sit side by side in `.statement_summary_table`; the image has a fixed
`height: 243px; margin-top: 4px` so its edges line up with the card number row and the table bottom
(about 13% vertical stretch). Change that height if the rows of the left table change.

`invoice.html` is a non-KVB demo: flexbox header and meta rows, no `@font-face` (relies on automatic
font registration), `@page { margin: 20mm 15mm 25mm 15mm; @bottom-right { content: "Page " counter(page) " of " counter(pages) } }`.

## Template catalogue

Pages and images come from `.\pdf <name> -NoOpen -Inspect` on the unrendered template. Fonts on every
page: `ArialMT`, `Arial-BoldMT`.

| Template | Pages | Images per page | Assets | Special positioning | Known warnings |
|----------|-------|-----------------|--------|---------------------|----------------|
| `invoice` | 1 | 1 | `logo.svg` | none | none |
| `kvb_corporate_consolidated_complete` | 4 | 1,1,1,2 | `kvb_corporate_statement_banner.jpg`, `signature.jpg` | banner date absolute | 2 × `Last row is not completed` |
| `kvb_corporate_individual` | 4 | 1,1,1,2 | same as above | banner date absolute | 2 × `Last row is not completed` |
| `kvb_retail_honour_statement` | 2 | 6,4 | `kvb_retail_bank_logo.jpg`, `kvb_retail_user_details_banner.jpg`, `kvb_retail_home_loan.jpg`, `kvb_retail_footer.jpg` | home loan image fixed height | 2 × `Last row is not completed`, 3 × `Sum of table columns is greater than 100%`, 4 × `Table width is more than expected` |
| `kvb_retail_honour_end_page` | 3 | 0,0,2 | `kvb_retail_honour_background.jpg`, `signature.jpg` | `.signature { bottom: 310px }` | none |
| `kvb_retail_alturas_end_page` | 3 | 0,0,2 | `kvb_retail_alturas_background.jpg`, `signature.jpg` | same as Honour | none |
| `kvb_retail_eternis_end_page` | 3 | 0,0,2 | `kvb_retail_eternis_background.jpg`, `signature.jpg` | same as Honour | none |
| `kvb_retail_oura_end_page` | 3 | 0,0,2 | `kvb_retail_oura_background.jpg`, `signature.jpg` | same as Honour | none |
| `kvb_retail_platinum_end_page` | 3 | 0,0,2 | `kvb_retail_platinum_background.jpg`, `signature.jpg` | same as Honour | none |
| `kvb_retail_samara_end_page` | 3 | 0,0,2 | `kvb_retail_samara_background.jpg`, `signature.jpg` | same as Honour | none |

Notes:
- The `Last row is not completed` warnings come from the transactions table: with the FreeMarker tags
  printed as text, its one `<tr>` holds all branches' `<td>`s. Removing the `<#list>` block removes both
  warnings (tested on `kvb_corporate_individual`). Production renders the list first. Treat them as the baseline, not as errors.
- The corporate siblings share the same final pages: page 3 has the interest tables and the joining/annual
  fee table, page 4 has the grievance officer table and `.gst-signature-row` in one
  `.static-info-container` (no EMI conversion table; that table is only on the retail end pages). They differ only in the individual file's CIF/EMAIL lines and its
  5-column reward table (`.reward-list-table`, adds `${rewardExpireNext30Days}`).
- The six retail end pages are copies of Honour that differ only in the page 3 background `<img>`;
  pages 1 and 2 render pixel-identical. Make a change in Honour, then copy it to the others.

## Assets

`templates/assets/fonts`: `ARIAL.TTF`, `ARIALBD.TTF` only. No italic or bold-italic file. `ARIAL.TTF`
contains the `₹` glyph.

| Folder | Used by templates | Not used yet |
|--------|-------------------|--------------|
| `images/kvb_individual/` | `kvb_corporate_statement_banner.jpg`, `kvb_retail_alturas_background.jpg`, `kvb_retail_bank_logo.jpg`, `kvb_retail_eternis_background.jpg`, `kvb_retail_footer.jpg`, `kvb_retail_home_loan.jpg`, `kvb_retail_honour_background.jpg`, `kvb_retail_oura_background.jpg`, `kvb_retail_platinum_background.jpg`, `kvb_retail_samara_background.jpg`, `kvb_retail_user_details_banner.jpg`, `signature.jpg` | none |
| `images/jana_individual/` | none (no Jana template yet) | `account_details_banner.jpg`, `clou_banner.jpg`, `past_dues.jpg`, `pay_bill.jpg`, `paytm_account_details_banner.jpg`, `paytm_footer.jpg`, `paytm_postpaid.jpg`, `repayement_banner.jpg`, `transaction_banner.jpg` |
| `images/` | `logo.svg` (invoice) | |

Reference assets with paths relative to the HTML file: `src="assets/images/kvb_individual/signature.jpg"`.

## FreeMarker placeholders

The KVB templates are FreeMarker templates: `${name}`, `${txn.amount}`, `<#list ... as ...>`,
`<#if ...>`, `<#elseif ...>`, `<#else>`, `</#if>`, `</#list>`, `??`, `?upper_case`. Production fills
them before conversion. Rules:
- Never fill, rename, reformat, move or remove them, unless the user asks for that exact change.
- In the local PDF they print as literal text (`${customerName}`). That is expected, not a bug.
- New dynamic content uses the same syntax and the naming style already in the file (lower camel
  case, e.g. `${rewardExpireNext30Days}`), and only when the user names the field.

## House style

- New tables, sections and pages copy the classes and inline styles of the existing ones in the same
  file. In KVB `.static-info-container` pages, tables are
  `<table class="list-table" style='border-collapse: collapse;border: 1px solid black;'>` with plain
  `<th>` headers; row-label cells use `style="text-align:center"` and `<b>`. New sections are
  `<li><strong>Heading</strong> ...</li>` inside `ul.static-info-list`.
- Don't add classes the file's tables don't use (a defined but unused `.grey-row` header was rejected).
- To tighten spacing around one table, use inline `margin-top: 2px; margin-bottom: 2px` on it rather
  than changing `.list-table`.
- Templates may contain older copies of a page inside `<!-- ... -->`. Edit the live copy.

## Incoming templates

Templates copied from the production Spring Boot project may need these fixes before they convert
locally (production uses the same paths after the fix):
- `classpath:/static/...` image paths → `assets/images/...` (iText can't load `classpath:`).
- `@font-face` with `local('Arial'), url('https://.../ARIAL.woff')` → the two local `@font-face`
  rules in [Anatomy](#anatomy). Not for the retail end pages: they keep the CDN rule.
- Image extensions that don't match the file on disk (`signature.png` vs `signature.jpg`): list the
  folder and use the real name.
- The typo `<li></strong>Heading</strong>` makes the heading non-bold; fix it to `<strong>`.
