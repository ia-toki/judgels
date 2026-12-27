# Screenshots

Before/after screenshots show reviewers what a change looks like. Take them with `browse.mjs`, described in [SKILL.md](SKILL.md#use-the-browser).

## 1. Plan the shots

- **What to capture:** the state the change is about, e.g. the open dialog or the row with the new tag. Usually one to three shots.
- **Data:** the shots are public, so show only `agent-` data. When a page lists other data too, crop it out with `--clip`, or open a page that doesn't.
- **Viewport:** the default, 1440x1000. Add `--viewport 390x844` when the change touches a layout that differs on mobile.
- **Crop:** pass `--clip <selector>` to capture only the changed component. When the surrounding layout matters, use `--clip .app-content`, because the header shows the developer's own site name.
- **Arrow:** in after shots only, pass `--arrow <selector>` to point at the changed element. Skip it when the whole shot is the change, or the change removes something.

Save the shots in one directory outside the repository, e.g. in your scratchpad directory, as `before-<slug>.png` and `after-<slug>.png`, with the same `<slug>` for the same page or state.

Unless the user already asked for screenshots, ask whether they want them, naming the shots you planned. When no one is there to answer, take them without asking.

## 2. Capture the after shots

With `OUT` set to the directory of the shots:

```bash
node .agents/skills/verify/scripts/browse.mjs /contests --no-snapshot \
  --screenshot "$OUT/after-contest-list.png" \
  --clip '.content-row:has-text("agent-contest")' \
  --arrow '.content-row:has-text("agent-contest") .content-row__status'
```

To reach a state by interacting, do it in `--eval`; `--screenshot` runs after it. For several shots in one run, or for something that disappears, such as a toast, call `screenshot(path, { clip, arrow })` in the eval, with `OUT` exported so that `process.env.OUT` resolves.

## 3. Capture the before shots

Capture the same states with the same commands, without `--arrow`, on a second client that serves the code without the change. Leave the developer's checkout and client alone: never switch its branch or stash its changes for this.

From the root of the repository, with `WORKTREE` set to a new path outside it:

```bash
git worktree add --detach "$WORKTREE" "$(git merge-base HEAD origin/master)"
cp judgels-client/public/var/conf/judgels-client.js "$WORKTREE/judgels-client/public/var/conf/"
cd "$WORKTREE/judgels-client" && yarn install --frozen-lockfile
yarn start --port 3100 --strictPort # in the background
```

Then, from the root of the repository, run the commands with `JUDGELS_URL=http://localhost:3100` in front. Once done, stop that client, i.e. the process that listens on port 3100, and remove the worktree with `git worktree remove --force "$WORKTREE"`.

Both clients call the same server. When the change is in the server, take the before shots before the developer restarts it with the change; if it already runs the change, take after shots only.

For a new page with nothing to compare, take after shots only.

## 4. Check every shot

Open each PNG before using it, and retake any that:

- doesn't show the state the change is about, or shows it half loaded;
- shows data that isn't `agent-` data, other than `superadmin`;
- has an arrow pointing at the wrong element.

Before and after should match in viewport, crop, user and data, so that the only difference is the change.

Then show them to the user, and ask whether to adjust anything. When no one is there to see them, skip this:

```bash
node .agents/skills/verify/scripts/preview.mjs "$OUT" # writes $OUT/preview.html
open "$OUT/preview.html"
```

## 5. Put them in the PR

The screenshots go at the end of `## What`, as in [create-pr](../create-pr/SKILL.md):

```markdown
| | Before | After |
|---|---|---|
| Contest list | ![before](./before-contest-list.png) | ![after](./after-contest-list.png) |
```

With one pair, leave out the first column. With after shots only, list them without a table.

Upload the shots while opening the PR with way 1, or before it with way 2. Uploads are public and permanent, so upload only shots that the user has seen, or that passed step 4 when no one is there. Use the first way that works:

1. **`gh --attach`**, if `gh pr create --help` lists it. Save the PR description in `$OUT`, because its `./` references are relative to its own folder. Then pass one `--attach "$OUT/<file>.png"` per image to `gh pr create` or `gh pr edit`, along with `--body-file`; `gh` uploads the files and replaces the references with their URLs.
2. **The upload endpoint**, for an older `gh`. Upload each image, then put the returned URL in the table:

   ```bash
   ID=$(gh api repos/ia-toki/judgels --jq .id)
   gh api -X POST "https://uploads.github.com/user-attachments/assets?name=after-contest-list.png&content_type=image/png&repository_id=$ID" \
     -H 'Content-Type: application/octet-stream' --input "$OUT/after-contest-list.png" --jq .url
   ```

3. **By hand.** Give the user the paths of the PNGs to drag into the PR description.

Afterwards, check that the description has no `](./` left. Never commit the images to the repository.
