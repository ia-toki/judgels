---
name: verify
description: Verify a change before calling it done, with lint, tests and a check in the locally running Judgels app, through its API and a browser. Use whenever a change needs verifying, when asked to check, test or screenshot a change or a page, or when the local app, its API or its data are involved.
---

# Verify a change

Prove that the change works with evidence, not by reading the code. Pick the checks that fit the change.

## 1. Lint and tests

Run the ones for the code you changed, as in the Testing section of the root `AGENTS.md`, and update the tests whose behavior changed.

## 2. Check the change in the local app

After changing the client or an endpoint it calls, check the change in the locally running app: the client on `localhost:3000` and the server on `localhost:9101`. Skip this when the change can't affect the running app, e.g. docs or tests only.

The developer starts the app; when it is down, ask them to start it. The client picks up changes by itself, but the server doesn't: after changing the server, ask them to restart it.

When the change is in another worktree, the developer's client doesn't show it. Serve that worktree on another port, as for the before shots in [screenshots.md](screenshots.md#3-capture-the-before-shots), and set `JUDGELS_URL` to it.

### Use only `agent-` data

In the locally running app, create and modify only what has a slug, username or name starting with `agent-`, e.g. a problem with slug `agent-batch-problem`. A username can't contain dashes, so start a new one with `agent_`, e.g. `agent_contestant`. Call the existing API endpoints for this. Reuse an `agent-` entry from an earlier run, unless creating one is what you're checking.

Everything else is the developer's own data: read it, and leave it as it is.

### Use the browser

`scripts/browse.mjs` opens a page in a headless browser, logged in, and reports its URL, its problems and an ARIA snapshot of what it shows:

```bash
node .agents/skills/verify/scripts/browse.mjs <path> [options]
```

| Option | Purpose |
|---|---|
| `--as <username>` | The user to log in as. Default `superadmin`, which is also the user to call the API as. For any other user, e.g. a contestant, use an `agent-` user, and give such a user its username as its password. `guest` stays logged out. |
| `--wait-for <selector>` | Wait for a Playwright selector, e.g. `'text=Scoreboard'`. |
| `--eval <code>` / `--eval-file <path>` | Async Playwright code with `page`, `screenshot(path, { clip, arrow })` and `loaded()` in scope; its `return` value is printed. In a long one, use `console.log` as you go, because the value is lost when it throws. |
| `--screenshot <path>` | Save a screenshot, outside the repository, after the eval. |
| `--clip <selector>` | Crop the screenshot to the first element matching the selector. |
| `--arrow <selector>` | Point a red arrow at the first element matching the selector in the screenshot. |
| `--viewport <WxH>` | Default `1440x1000`; e.g. `390x844` for mobile. |
| `--no-snapshot` | Skip the ARIA snapshot. |

Each run starts a fresh browser, so chain interactions in one `--eval`. After a click that navigates, call `await loaded()` before reading the page:

```bash
node .agents/skills/verify/scripts/browse.mjs /contests --eval '
  await page.locator(".content-row").first().click();
  await page.waitForURL(/\/contests\/.+/);
  await loaded();
  return page.getByRole("heading").first().innerText();
'
```

- Check the state the change is about, not just that the page loads, and each role it affects, e.g. contestant and manager.
- For a bug fix, reproduce the bug without the change first if you can, so you know that the check would catch it.
- For a refactor, open the affected pages once.
- The problems are console errors, page errors and failed requests. Before blaming the change for one, check whether `master` has it too.

For before/after screenshots, follow [screenshots.md](screenshots.md).

### Submit solutions

For graded submissions, submit a source file through the API: with `fake: true` under `judgels.grading` in `judgels-server.yml`, the server grades them itself. The name of the file picks the result, as `<verdict>[-<score>]`: `wa-40-solution.cpp` is Wrong Answer with a score of 40, and any other name is accepted.

## 3. Report

Say what you ran, what it showed, and what you couldn't check. List the paths of any screenshots.
