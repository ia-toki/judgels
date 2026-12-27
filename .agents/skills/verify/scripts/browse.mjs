// Opens a page of the locally running client, logged in, and reports what it shows.
//
//   node browse.mjs <path> [options]
//
// The options are described in ../SKILL.md.
import { mkdirSync, readFileSync, realpathSync } from "node:fs";
import { dirname, resolve, sep } from "node:path";
import { fileURLToPath } from "node:url";
import { parseArgs } from "node:util";

import {
  openApp,
  takeScreenshot,
} from "../../../../judgels-client/scripts/browser.mjs";

const REPOSITORY = realpathSync(
  fileURLToPath(new URL("../../../..", import.meta.url)),
);
const LOADING_SELECTOR = ".bp6-spinner, .bp6-skeleton, .bp6-progress-bar";
const LOADING_TIMEOUT = 15000;
const ACTION_TIMEOUT = 10000;

function parseOptions() {
  const { values, positionals } = parseArgs({
    allowPositionals: true,
    options: {
      as: { type: "string", default: "superadmin" },
      "wait-for": { type: "string" },
      eval: { type: "string" },
      "eval-file": { type: "string" },
      screenshot: { type: "string" },
      clip: { type: "string" },
      arrow: { type: "string" },
      viewport: { type: "string", default: "1440x1000" },
      "no-snapshot": { type: "boolean", default: false },
    },
  });
  if (positionals.length !== 1) {
    throw new Error("Usage: node browse.mjs <path> [options]");
  }
  const viewport = values.viewport.match(/^(\d+)x(\d+)$/);
  if (!viewport) {
    throw new Error(
      `--viewport must look like 1440x1000, not ${values.viewport}`,
    );
  }
  if ((values.clip || values.arrow) && !values.screenshot) {
    throw new Error("--clip and --arrow need --screenshot");
  }
  if (values.screenshot) {
    screenshotTarget(values.screenshot);
  }
  return {
    ...values,
    path: positionals[0],
    code: values["eval-file"]
      ? readFileSync(values["eval-file"], "utf8")
      : values.eval,
    viewport: { width: Number(viewport[1]), height: Number(viewport[2]) },
  };
}

function screenshotTarget(path) {
  const target = resolve(path);
  if (target.startsWith(REPOSITORY + sep)) {
    throw new Error(
      `Save screenshots outside the repository, not in ${target}`,
    );
  }
  return target;
}

// Waits until nothing has been loading for a moment, because a spinner may only show up after the first render.
async function waitUntilLoaded(page) {
  const deadline = Date.now() + LOADING_TIMEOUT;
  let quietSince = Date.now();
  while (Date.now() < deadline) {
    if (
      await page.locator(LOADING_SELECTOR).filter({ visible: true }).count()
    ) {
      quietSince = Date.now();
    } else if (Date.now() - quietSince >= 1000) {
      return true;
    }
    await page.waitForTimeout(100);
  }
  return false;
}

async function main() {
  const options = parseOptions();
  const { browser, page, problems } = await openApp({
    ...(options.as === "guest" && { username: null }),
    // An `agent-` user has its username as its password.
    ...(!["guest", "superadmin"].includes(options.as) && {
      username: options.as,
      password: options.as,
    }),
    viewport: options.viewport,
  });
  page.setDefaultTimeout(ACTION_TIMEOUT);

  const loaded = () => waitUntilLoaded(page);
  const screenshot = async (path, { clip, arrow } = {}) => {
    const target = screenshotTarget(path);
    mkdirSync(dirname(target), { recursive: true });
    await takeScreenshot(page, target, {
      clip: clip && page.locator(clip).first(),
      arrow: arrow && page.locator(arrow).first(),
    });
    console.log("screenshot:", target);
  };

  let failure;
  try {
    await page.goto(options.path);
    try {
      await loaded();
      if (options["wait-for"]) {
        await page.locator(options["wait-for"]).first().waitFor();
      }
      if (options.code) {
        const AsyncFunction = async function () {}.constructor;
        const run = new AsyncFunction(
          "page",
          "screenshot",
          "loaded",
          options.code,
        );
        const result = await run(page, screenshot, loaded);
        if (result !== undefined) {
          console.log("eval:", result);
        }
      }
    } catch (error) {
      failure = error;
    }

    const finished = await loaded();
    if (options.screenshot && !failure) {
      try {
        await screenshot(options.screenshot, options);
      } catch (error) {
        failure = error;
      }
    }
    console.log("url:", page.url());
    if (!finished) {
      console.log(
        "STILL LOADING: the snapshot and the screenshot are incomplete",
      );
    }
    console.log(
      "problems:",
      problems.length ? `\n  ${problems.join("\n  ")}` : "none",
    );
    if (!options["no-snapshot"]) {
      console.log(`\n${await page.locator("body").ariaSnapshot()}`);
    }
  } finally {
    await browser.close();
  }
  if (failure) {
    throw failure;
  }
}

main().catch((error) => {
  console.error(`\n${error.message}`);
  if (error.cause) {
    console.error(`Caused by: ${error.cause.message}`);
  }
  process.exit(1);
});
