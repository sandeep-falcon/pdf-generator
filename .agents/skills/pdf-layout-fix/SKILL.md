---
name: pdf-layout-fix
description: Fix a PDF that looks wrong - overlap, cut-off or misplaced signature, content outside the border, bad page breaks, missing image or font, wrapping columns, upright italics.
---

# PDF layout fix

## When to use

The user reports or a screenshot shows the PDF looking wrong. Adding content is
[html-template-development](../html-template-development/SKILL.md).

## Inputs

- Template name and page; a screenshot if given (bold headings help find the right page).
- What it should look like. If the request is unclear ("fix it"), ask what correct looks like.

## Find the cause

1. Reproduce: run [pdf-verification](../pdf-verification/SKILL.md) steps 1–3 and its visual step on
   the reported page. Write down the baseline (pages, images, warnings).
2. Locate the element in the live copy of the HTML (not a commented-out page).
3. Match the symptom:

   | Symptom | Likely cause | First fix to try | Pitfall |
   |---------|--------------|------------------|---------|
   | Signature or block overlaps text, or sits outside the bordered box | `position: absolute` against the page; content above it changed | Re-tune `bottom`/`top`; if it keeps breaking, move it into normal flow as `inline-block` columns (`.gst-signature-row` pattern) | P1 |
   | Signature or billing text cut off at the page bottom | Absolute block tied to a table that splits across pages | Put the block on its own page or in normal flow | P2 |
   | Unwanted blank page or content on the wrong page | Extra `div.page`, too much content for one page | Count `.page` divs vs pages; shorten spacing or split the page | - |
   | Table row split across pages | No `page-break-inside: avoid` on its rows | Add it to that table's `tr` | - |
   | Column drops below its neighbour | Widths + margins + whitespace ≥ 100% | Reduce one width by 1–3% | P7 |
   | Wide gaps between words | `text-align: justify` in a narrow column | Left-align | P3 |
   | Too much space around a table | `.list-table` margins | Inline `margin-top: 2px; margin-bottom: 2px` | P8 |
   | Label wraps in a narrow first column | Auto column width | `white-space: nowrap` on that column's cells | - |
   | Image missing | Wrong path/extension, `classpath:` | Fix `src` to the real file under `assets/` | P6 |
   | Wrong font or italics upright | `font-family` mismatch, no italic file | Fix the family; add the italic file or drop italics | P4 |
   | Overlay text hidden behind background | No stacking | `position: absolute` + `z-index` after the `<img>` | P9 |

   Details for each: [styling.md#known-pitfalls](../../docs/styling.md#known-pitfalls).

## Fix

1. Change one property at a time, on the specific element (inline style or a selector that matches
   only it). Never change `body` width, `.page`, or shared classes for one element.
2. Re-run the verification after each change and compare with the baseline.
3. Compare with the sibling template (Eternis ↔ Honour, corporate individual ↔ consolidated): the
   sibling may already have a working version of the same block. Honour and Eternis use different
   `.signature { bottom }` values because their content differs; don't copy offsets blindly.
4. Preserve all FreeMarker syntax. Remember production values can be longer than the placeholders
   (P12): leave some room.
5. Stop when the reported problem is gone and nothing else changed (same pages, images, warnings
   unless the fix was meant to change them).

## Update docs

Run [docs-maintenance](../docs-maintenance/SKILL.md). New cause or fix: add a pitfall row in
styling.md, and a symptom row here if it is likely to recur. Changed offsets or pages: update the
catalogue row.

## Done when

- The reported symptom is gone in a visual check of the affected page.
- pdf-verification passes with no new warnings; siblings checked if the fix was shared.
- docs-maintenance step done, or no row in the impact map applies.

## Read more

- Page setup, units, fonts: [styling.md](../../docs/styling.md)
- Template structure: [html-templates.md#anatomy](../../docs/html-templates.md#anatomy)
