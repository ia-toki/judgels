<!--
Link the related issue:
- "Fixes #123" when merging resolves it.
- "Part of #123" when it doesn't.
- Remove the line when there is no issue.
-->

Fixes #

## What

<!--
- One sentence starting with a verb in the imperative, saying what changes for users or developers, not which class changes.
- When behaviour differs by case, add a short bulleted list (about five items at most) or a small before/after table.
- Code changes go under Details, except in a refactor, where the code's structure is what changes: say what moves where, in a short list if it has several parts.
- For a change users can see, end with before/after screenshots.
-->

## Why

<!--
At most two short paragraphs, in the past tense.
- The first, one to three sentences without identifiers from the code (class, method, endpoint or option names), says what was wrong or the goal the change serves, and who was affected and how often (say so if it was rare).
- The second says how the code worked before and what caused the problem, or for a change of approach what the old approach cost, only as much as a reader needs to follow it.
- Stop there: the fix belongs in What, and measurements, examples, scope decisions and limitations belong in Details.
- Connect the sentences (because, so, but, however).
- Restate the motivation of a linked issue or earlier PR in your own words: Why must make sense without opening a link.
-->

## Details

<!--
Everything What and Why leave out, so nothing is dropped. Prefer a list, so a reviewer can scan it:
- Which classes, endpoints or migrations change and how.
- Trade-offs, rejected alternatives and scope decisions.
- Measurements and case-by-case walkthroughs.
- Work left for a follow-up.
Keep the blank lines inside the block, so that GitHub renders the Markdown. Remove this section only when What already names everything the diff does.
-->

<details>
<summary>Click to view details</summary>

-

</details>

## How to Test

<!--
Numbered steps that a reviewer can follow in the local app:
- Keep each step to one action and its result: where to go, what to do and what to expect. Start with any setup it needs, e.g. a contest with a certain option.
- For a fix, also say what happens without it.
- Don't list tests or CI runs: the checks already show them.
- Run every step before asking for review. Keep a step you couldn't run in the list, and say after the steps why.
- Remove this section when there is nothing to run, e.g. for a docs-only change.
-->

1.
