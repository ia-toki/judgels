---
name: create-pr
description: Commit the current change and open a GitHub pull request for it, with the commit message and PR description in this repository's format. Use whenever committing, pushing a branch or creating a pull request in this repository.
---

# Create a pull request

A pull request holds one commit. Its message and the PR follow the format below; write both before running any git command.

## 1. Write the subject

`<area>: <Summary>`, with area lowercase and summary in sentence case, e.g. `contest: Allow higher division to participate unofficially`.

- **Area** is the part of Judgels the change touches, e.g. `client`, `contest`, `ci`, `doc`, `test`. When several fit, pick the one that tells a reader scanning `git log` the most. When none fits, run `git log --format=%s | sed 's/:.*//' | sort | uniq -c | sort -rn` for precedent before naming a new one.
- **Summary** starts with a verb in the imperative: `Show`, `Fix`, `Require`, `Store`.
- **Breaking:** append ` (BREAKING)` to the area when an existing deployment breaks on upgrade unless its operator acts, e.g. a changed config key or format, or deployment templates that must be redeployed together with the app: `client (BREAKING): Move API version out of apiUrl`. Check the diff for changes to config classes, `judgels-server.yml`, deployment files and migrations that need manual steps.

## 2. Write the commit body

Two plain paragraphs of one or two sentences each, with no labels, lists or headings. The first states the problem in the past tense: first what was wrong or missing, then, for a bug, what caused it. The second states the fix: how this change solves it, in the present tense.

Example:

```
client: Show archive first in problem set rows and stop muting usernames

Problem set rows showed the problem set description above the archive description, the reverse of the intended order. Usernames in these rows were also faded, because the row text was muted with an opacity that its children cannot override.

Rows now show the archive description first. Row text is muted with the secondary text colors instead, so usernames keep their full rating color.
```

## 3. Write the PR description

The PR title is the commit subject. The description draws on the commit body, but readers scan What and Why, often without knowing the code. Put the summary first and the context after it, and move what only a careful reviewer needs to Details. Context that doesn't fit What and Why goes to Details; don't drop it.

First add a `## What` heading: one sentence starting with a verb in the imperative, like the subject's summary, saying what changes for users or developers, not which class changes. When behaviour differs by case, add a short bulleted list (about five items at most) or a small before/after table. Code changes go under Details. For a refactor, what changes for developers is the code's structure: say what moves where, in a short list if it has several parts.

Then add a `## Why` heading: at most two short paragraphs, in the past tense. The first, one to three sentences without identifiers from the code (class, method, endpoint or option names), says what was wrong or the goal the change serves, and who was affected and how often (say so if it was rare). The second says how the code worked before and what caused the problem, or for a change of approach what the old approach cost, only as much as a reader needs to follow it. Stop there: the fix belongs in What, and measurements, examples, scope decisions and limitations belong in Details. Connect the sentences (because, so, but, however). Restate the motivation of a linked issue or earlier PR in your own words: Why must make sense without opening a link.

Then add a `## Details` heading listing what What and Why leave out: which classes, endpoints or migrations change and how, trade-offs, rejected alternatives, scope decisions, measurements, case-by-case walkthroughs, and work left for a follow-up. Put the list in a collapsed `<details>` block whose `<summary>` is `Click to view details`, with a blank line after `<summary>` and before `</details>` so that GitHub renders the Markdown inside. Prefer a list when there are several parts, so a reviewer can scan it. Leave out Details only when What already names everything the diff does.

```
## What

Let users from a higher division register as unofficial contestants in contests that allow it.

- Users in the contest's division register as official contestants, as before.
- Users from a higher division register as unofficial contestants when the contest allows it, and still can't register otherwise.

## Why

Before this change, users whose rating fell in a higher division couldn't register for a contest that allowed higher divisions to take part unofficially, so they could never join it.

This was because the option was applied to ratings and scoreboards but not to registration, which rejected these users as being in the wrong division.

## Details

<details>
<summary>Click to view details</summary>

- `ContestContestantRoleChecker` accepts a user whose division number is lower than the contest's, and only when the division option `allowHigherDivisionsUnofficially` is set. Before, it returned `REGISTRABLE_WRONG_DIVISION` for them.
- Ratings and scoreboards already treat these users as unofficial, so nothing else changes.

</details>
```

## 4. Commit, push and open the PR

Unless told specifically otherwise, every pull request targets `master`, from its own branch made from the latest `master` and pushed to `origin`.

Omit tool attribution such as a "Generated with Claude Code" footer or a `Co-Authored-By` trailer.
