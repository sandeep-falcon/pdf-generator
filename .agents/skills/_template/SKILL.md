---
name: <skill-name, lower-kebab-case, same as the folder>
description: <one line: the task this skill handles and the words a request would use. Max 200 characters.>
---

# <Skill title>

Copy this file to `.agents/skills/<skill-name>/SKILL.md`, fill every section, delete the hints in
angle brackets, and register the skill in `AGENTS.md` and `.agents/docs/index.md#routing-table`
(see [docs-maintenance](../docs-maintenance/SKILL.md#add-a-new-skill-or-doc)). Max 90 lines.

## When to use

<Requests this skill handles. One line on what it doesn't handle and which skill does.>

## Inputs

<What to find out from the request or the repo before starting: file names, expected result.>

## Add new

<Numbered steps for creating a new item. Commands written out in full.>

## Edit existing

1. Read the item and its doc entry (<link to the catalogue or doc section>).
2. <Steps for the change, smallest change first.>
3. Check siblings that share the pattern: <which ones>.

## Verify

<Commands and what their output must show. Link to pdf-verification instead of repeating it.>

## Update docs

Run [docs-maintenance](../docs-maintenance/SKILL.md). Rows that usually apply: <impact map rows>.

## Done when

- <Checkable result 1>
- <Checkable result 2>
- docs-maintenance step done, or no row in the impact map applies.

## Read more

- <Links to specific doc sections, only those this skill needs.>
