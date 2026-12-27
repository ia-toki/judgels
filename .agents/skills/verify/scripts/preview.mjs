// Writes <dir>/preview.html, which shows the before-*.png and after-*.png in <dir> side by side.
//
//   node preview.mjs <dir>
import { readdirSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";

const dir = resolve(process.argv[2] ?? ".");
const files = readdirSync(dir);
const slugs = [
  ...new Set(
    files
      .map((file) => file.match(/^(?:before|after)-(.+)\.png$/)?.[1])
      .filter(Boolean),
  ),
].sort();
if (slugs.length === 0) {
  console.error(`No before-*.png or after-*.png in ${dir}`);
  process.exit(1);
}

const cell = (file) =>
  `<td>${
    files.includes(file) ? `<img src="${encodeURIComponent(file)}">` : ""
  }</td>`;
const rows = slugs.map(
  (slug) =>
    `<tr><th>${slug}</th>${cell(`before-${slug}.png`)}${cell(
      `after-${slug}.png`,
    )}</tr>`,
);

const target = join(dir, "preview.html");
writeFileSync(
  target,
  `<!doctype html>
<meta charset="utf-8">
<title>Screenshot preview</title>
<style>
  body { font: 14px sans-serif; margin: 24px; }
  table { border-collapse: collapse; }
  th, td { border: 1px solid #d1d9e0; padding: 6px; vertical-align: top; }
  img { max-width: 100%; }
</style>
<table>
<tr><th></th><th>Before</th><th>After</th></tr>
${rows.join("\n")}
</table>
`,
);
console.log(target);
