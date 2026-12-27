---
name: create-pr
description: Commit the current change and open a GitHub pull request for it, with the commit message and PR description in this repository's format. Use whenever committing, pushing a branch or creating a pull request in this repository.
---

# Create a pull request

A pull request holds one commit. Its message and the PR follow the format below.

This is a public repository: leave out internal URLs, credentials and private data from deployments, and don't mention people's names.

## 1. Write the subject

`<area>: <Summary>`, with area lowercase and summary in sentence case, e.g. `contest: Allow higher division to participate unofficially`.

- **Area** is the part of Judgels the change touches, e.g. `client`, `contest`, `ci`, `doc`, `test`. When several fit, pick the one that tells a reader scanning `git log` the most. When none fits, run `git log --format=%s | sed 's/:.*//' | sort | uniq -c | sort -rn` for precedent before naming a new one.
- **Summary** starts with a verb in the imperative: `Show`, `Fix`, `Require`, `Store`.
- **Breaking:** append ` (BREAKING)` to the area when an existing deployment breaks on upgrade unless its operator acts, e.g. a changed config key or format, or deployment templates that must be redeployed together with the app: `client (BREAKING): Move API version out of apiUrl`. Check the diff for changes to config classes, `judgels-server.yml`, deployment files and migrations that need manual steps.

## 2. Write the commit body

- Plain paragraphs, with no labels, lists or headings.
- All but the last say why the change was needed, in the past tense: first what was wrong or missing, then, for a bug, what caused it.
- The last says how this change solves it, in the present tense.
- Keep it complete but short enough to read in `git log`. This repository squash-merges PRs with their commit's message, so this is what `master`'s history keeps, and the merged subject links to the PR, whose description gives the full context.

Example:

```
client: Show archive first in problem set rows and stop muting usernames

Problem set rows showed the problem set description above the archive description, the reverse of the intended order. Usernames in these rows were also faded, because the row text was muted with an opacity that its children cannot override.

Rows now show the archive description first. Row text is muted with the secondary text colors instead, so usernames keep their full rating color.
```

## 3. Write the PR description

The PR title is the commit subject.

**Write it from the whole change**, not by copying the commit body: first read the full diff (`git diff $(git merge-base HEAD origin/master)`, plus any new files that aren't committed yet), the linked issue and any earlier PRs in the same effort. Readers scan What and Why, often without knowing the code, so move what only a careful reviewer needs to Details.

**Start from a copy of the template**, [`.github/PULL_REQUEST_TEMPLATE.md`](../../../.github/PULL_REQUEST_TEMPLATE.md), which says what each section holds in its HTML comments:

1. Copy it to a file outside the repository, e.g. `cp .github/PULL_REQUEST_TEMPLATE.md "$BODY"`, with `BODY` in your scratchpad directory or from `mktemp`.
2. Fill in each section by following its comment and the example below, then delete the comments. No `<!--` may be left.
3. Pass the file as `--body-file "$BODY"` to `gh pr create`, and to `gh pr edit` when you update the description.

On top of the template:

- **Screenshots:** take and upload them as in [verify/screenshots.md](../verify/screenshots.md).
- **How to Test:** start a step with `🤖☑️` only when you ran it on the code you're pushing and saw its expected result; reading the code or a passing test doesn't count. Leave a step you couldn't run unmarked. A step that fails is a bug: fix it or ask the user, and don't reword the step to match.
- **`## Agent Report`**, after How to Test, instead of the template's explanation after the steps. Leave it out when there is no How to Test. Add the lines that apply:
  - "🤖☑️ Tested by the agent in the local app."
  - "⚠️ The agent didn't run step 3: <why>." The reason must be something that blocked you, e.g. the app is down and the user didn't start it, the step needs a real VM, or it would change data that isn't `agent-` data. "It needs a logged-in browser" isn't one: run the step.

A finished description:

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

## How to Test

1. 🤖☑️ As an admin, create a Division 2 contest that allows higher divisions to take part unofficially.
2. 🤖☑️ As a user whose rating is in Division 1, open the contest and register. Verify that you are registered as an unofficial contestant. Without this change, the contest shows "Your rating is not allowed for this contest division" instead.
3. 🤖☑️ Turn the option off, and open the contest as another Division 1 user. Verify that you can't register.
4. Finish the contest and apply its rating changes. Verify that the unofficial contestant's rating stays the same.

## Agent Report

🤖☑️ Tested by the agent in the local app.

⚠️ The agent didn't run step 4: it would change the ratings of users that aren't `agent-` data.
```

## 4. Commit, push and open the PR

1. Unless told specifically otherwise, every pull request targets `master`, from its own branch made from the latest `master` and pushed to `origin`.
2. Run the [`verify`](../verify/SKILL.md) skill on the final code, unless you already did. In its app check, run each How to Test step and mark it as above.
3. For a change users can see, take the screenshots as in [verify/screenshots.md](../verify/screenshots.md), which says when to ask the user about them.
4. Commit, push, and open the PR with `--body-file "$BODY"`.

Omit tool attribution such as a "Generated with Claude Code" footer or a `Co-Authored-By` trailer.

## 5. Update a PR

Keep the PR at one commit: amend it and push with `--force-with-lease`. If the PR has commits you didn't make, ask first.

After each push, rerun the How to Test steps it affects. When it changes what the PR does, rewrite the commit message, the description and the Agent Report to match.
