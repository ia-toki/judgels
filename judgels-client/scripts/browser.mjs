import { chromium } from 'playwright';

const BASE_URL = process.env.JUDGELS_URL || 'http://localhost:3000';
const DEFAULT_USERNAME = process.env.JUDGELS_USERNAME || 'superadmin';
const DEFAULT_PASSWORD = process.env.JUDGELS_PASSWORD || 'superadmin';

// Logs in through the login form, so that the session ends up in localStorage exactly as the client writes it.
export async function logIn(page, { username = DEFAULT_USERNAME, password = DEFAULT_PASSWORD } = {}) {
  try {
    await page.goto(`${BASE_URL}/login`);
    await page.getByLabel('Username or Email').fill(username, { timeout: 10000 });
    await page.getByLabel('Password').fill(password);
    await page.getByRole('button', { name: 'Log in' }).click();
    await page.locator('[data-key="username"]', { hasText: username }).waitFor({ timeout: 10000 });
  } catch (cause) {
    throw new Error(
      `Could not log in as ${username} at ${BASE_URL}. Are the client and the server running, and is the password right?`,
      { cause }
    );
  }
}

// Opens a browser on the locally running client, logged in unless `username` is null.
// `problems` collects the console errors, page errors and failed requests seen after the login.
export async function openApp({
  username = DEFAULT_USERNAME,
  password = DEFAULT_PASSWORD,
  headless = true,
  viewport = { width: 1440, height: 1000 },
} = {}) {
  const browser = await chromium.launch({ headless });
  try {
    const page = await browser.newPage({ baseURL: BASE_URL, viewport });

    if (username !== null) {
      await logIn(page, { username, password });
    }
    return { browser, page, problems: collectProblems(page) };
  } catch (error) {
    await browser.close();
    throw error;
  }
}

function collectProblems(page) {
  const problems = [];
  page.on('console', message => message.type() === 'error' && problems.push(`console: ${message.text()}`));
  page.on('pageerror', error => problems.push(`page: ${error.message}`));
  page.on('response', response => {
    if (response.status() >= 400) {
      problems.push(`${response.status()}: ${response.request().method()} ${response.url()}`);
    }
  });
  return problems;
}

// Saves a screenshot of the viewport, or of only the `clip` locator. `arrow` is a locator to point a red arrow at.
export async function takeScreenshot(page, path, { clip, arrow } = {}) {
  await clip?.scrollIntoViewIfNeeded();
  await arrow?.scrollIntoViewIfNeeded();
  const arrowBounds = await arrow?.evaluate(drawArrow);
  try {
    await page.screenshot({
      path,
      animations: 'disabled',
      ...(clip && { fullPage: true, clip: await clip.evaluate(getClipArea, arrowBounds) }),
    });
  } finally {
    await page.evaluate(() => document.getElementById('screenshot-arrow')?.remove());
  }
}

// Runs in the page. Returns the area of the element, extended to include the arrow, in page coordinates.
function getClipArea(element, arrowBounds) {
  const rect = element.getBoundingClientRect();
  const bounds = [
    { left: rect.left + scrollX, top: rect.top + scrollY, right: rect.right + scrollX, bottom: rect.bottom + scrollY },
    ...(arrowBounds ? [arrowBounds] : []),
  ];
  const x = Math.max(0, Math.min(...bounds.map(b => b.left)));
  const y = Math.max(0, Math.min(...bounds.map(b => b.top)));
  return {
    x,
    y,
    width: Math.max(...bounds.map(b => b.right)) - x,
    height: Math.max(...bounds.map(b => b.bottom)) - y,
  };
}

// Runs in the page. Draws the arrow from the first side of the element that has room for it in the viewport.
function drawArrow(element) {
  const LENGTH = 80;
  const HEAD = 20;
  const MARGIN = 16;
  const rect = element.getBoundingClientRect();
  const midX = (rect.left + rect.right) / 2;
  const midY = (rect.top + rect.bottom) / 2;
  const reach = LENGTH + MARGIN;
  const sides = [
    { tip: [rect.left - 4, midY], away: [-1, 0], fits: rect.left >= reach },
    { tip: [rect.right + 4, midY], away: [1, 0], fits: rect.right + reach <= innerWidth },
    { tip: [midX, rect.bottom + 4], away: [0, 1], fits: rect.bottom + reach <= innerHeight },
    { tip: [midX, rect.top - 4], away: [0, -1], fits: rect.top >= reach },
  ];
  const { tip, away } = sides.find(side => side.fits) ?? sides[0];
  const at = (distance, aside = 0) => [
    tip[0] + scrollX + away[0] * distance + away[1] * aside,
    tip[1] + scrollY + away[1] * distance + away[0] * aside,
  ];
  const [tipX, tipY] = at(0);
  const [tailX, tailY] = at(LENGTH);
  const [neckX, neckY] = at(HEAD);

  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.id = 'screenshot-arrow';
  svg.style.cssText =
    'position:absolute;left:0;top:0;width:1px;height:1px;overflow:visible;z-index:2147483647;pointer-events:none';
  svg.innerHTML = `<g stroke="#d63638" fill="#d63638" stroke-width="5" stroke-linejoin="round">
    <line x1="${tailX}" y1="${tailY}" x2="${neckX}" y2="${neckY}" stroke-linecap="round" />
    <polygon points="${[at(0), at(HEAD, 12), at(HEAD, -12)].join(' ')}" />
  </g>`;
  document.documentElement.appendChild(svg);

  return {
    left: Math.min(tipX, tailX) - MARGIN,
    top: Math.min(tipY, tailY) - MARGIN,
    right: Math.max(tipX, tailX) + MARGIN,
    bottom: Math.max(tipY, tailY) + MARGIN,
  };
}
