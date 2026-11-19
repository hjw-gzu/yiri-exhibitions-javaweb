// Run against a local built preview using an existing course account. No business writes.
const assert = require('node:assert/strict');
const { chromium } = require(require.resolve('playwright-core', { paths: [process.env.BROWSER_TEST_TOOLS] }));
const base = new URL(process.env.W3_UI_BASE);
assert.ok(['localhost', '127.0.0.1'].includes(base.hostname), 'Choose a local preview.');

async function run() {
  const browser = await chromium.launch({ executablePath: process.env.EDGE_PATH, headless: true });
  const page = await browser.newPage({ viewport: { width: 390, height: 844 }, locale: 'zh-CN' });
  try {
    await page.goto(new URL('/login', base).href);
    await page.getByLabel('登录账号', { exact: true }).fill('demo_curator');
    await page.getByLabel('密码', { exact: true }).fill(process.env.DEMO_PASSWORD);
    await page.getByRole('button', { name: '登录工作台' }).click();
    const followup = page.getByRole('link', { name: /查看超期借展/ });
    const total = Number((await followup.innerText()).match(/（(\d+)）/)[1]);
    const result = page.waitForResponse(r => new URL(r.url()).pathname === '/api/loans');
    await followup.click();
    const { data } = await (await result).json();
    assert.equal(data.total, total);
    const last = Math.max(1, Math.ceil(total / data.pageSize));
    const outdated = new URL(page.url());
    outdated.searchParams.set('page', String(last + 1));
    await page.goto(outdated.href);
    await page.waitForURL(url => url.searchParams.get('overdue') === 'true' && Number(url.searchParams.get('page') || 1) === last);
    if (total) {
      const due = page.locator('td[data-label="归还期限"]').first();
      await due.waitFor();
      const rect = await due.boundingBox();
      assert.ok(rect && rect.x >= 0 && rect.x + rect.width <= 391, 'Deadline must fit the phone screen.');
      await page.getByRole('link', { name: /查看记录/ }).first().click();
      await page.getByRole('link', { name: '← 返回借展记录' }).click();
      await due.waitFor();
      assert.equal(Number(new URL(page.url()).searchParams.get('page') || 1), last);
    } else {
      await page.getByRole('heading', { name: '当前条件下没有超期借展' }).waitFor();
    }
    console.log(JSON.stringify({ passed: true, total, lastPage: last, emptyState: !total, viewport: 390 }));
  } finally {
    await browser.close();
  }
}
run().catch(error => { console.error(error.message); process.exitCode = 1; });
