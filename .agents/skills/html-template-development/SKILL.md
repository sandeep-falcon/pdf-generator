---
name: html-template-development
description: Add a new HTML statement template or edit an existing one (content, tables, sections, pages, CSS, images, fonts) in templates/. Includes importing templates from the Spring Boot project.
---

# HTML template development

## When to use

New template, new page/section/table in a template, content or style edits, new or changed images
and fonts. A PDF that looks wrong is [pdf-layout-fix](../pdf-layout-fix/SKILL.md).

## Inputs

- Template name, or the bank, segment and variant for a new one.
- The content to add or change, and where (page number from the `<!-- Final Page N/M -->` comments
  or the heading text).
- The template's catalogue row: [html-templates.md#template-catalogue](../../docs/html-templates.md#template-catalogue).

## Add new

1. Name it `<bank>_<segment>_<variant>[_<part>].html` in `templates/` ([conventions.md#naming](../../docs/conventions.md#naming)).
2. Copy the `<head>` and `<style>` of the closest existing template of the same family
   ([html-templates.md#anatomy](../../docs/html-templates.md#anatomy)): corporate statement for
   statements with a repeating banner, retail end page for static end pages, `invoice.html` for
   anything non-KVB. Delete CSS rules the new file won't use.
3. Mark each page `<!-- Final Page N/M -->` above `<div class="page">`.
4. Images go in `templates/assets/images/<bank>_individual/` (create the folder for a new bank) and are
   referenced as `assets/images/<bank>_individual/<file>`. Check the real file extension on disk.
5. Fonts: use `font-family: "Arial", sans-serif` and the two `@font-face` rules from the anatomy
   (retail end pages: keep Honour's CDN rule). A new font family needs one file per weight/style in
   `templates/assets/fonts/`.
6. Imported from the Spring Boot project: apply
   [html-templates.md#incoming-templates](../../docs/html-templates.md#incoming-templates). Keep all
   FreeMarker syntax as it is.
7. Verify (below), then add a catalogue row with the measured pages, images and warnings.

## Edit existing

1. Re-read the part of the file you change (the user may have edited it). Edit the live copy, not a
   commented-out older page.
2. Preserve every `${...}` and `<#...>` exactly
   ([FreeMarker](../../docs/html-templates.md#freemarker-placeholders)).
3. New content copies the classes and inline styles of the same file's existing tables and sections
   ([house style](../../docs/html-templates.md#house-style)). No new classes unless the user asks.
4. Smallest change that does the job: inline style on the element you change before editing a
   shared class. Never change `body { width: 794px }` or `.page`.
5. Moving or adding content above an absolutely positioned block (retail `.signature`) shifts it:
   re-check it ([styling.md#known-pitfalls](../../docs/styling.md#known-pitfalls) P1).
6. Siblings: corporate individual ↔ consolidated share CSS and
   static text; the six retail end pages are identical apart from the background image. If the
   user's change is about shared content (bank text, tables, CSS), ask whether the sibling should
   get it too, unless they already said.

## Verify

Run [pdf-verification](../pdf-verification/SKILL.md) on the template, and on the sibling if you
changed it. For layout changes, do its visual step. Compare with the catalogue row.

## Update docs

Run [docs-maintenance](../docs-maintenance/SKILL.md). Usual rows: new template, edited template
(pages/images/offsets/warnings changed), new image or font, new pitfall found.

## Done when

- The requested change is in the live copy, and no FreeMarker syntax changed (compare with
  `git diff -- templates/<name>.html`).
- pdf-verification passes for the template and any changed sibling.
- New templates have a catalogue row; changed ones have an updated row if numbers changed.
- docs-maintenance step done, or no row in the impact map applies.

## Read more

- CSS that works and page setup: [styling.md](../../docs/styling.md)
- Asset inventory: [html-templates.md#assets](../../docs/html-templates.md#assets)
