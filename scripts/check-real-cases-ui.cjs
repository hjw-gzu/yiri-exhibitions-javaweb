const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
const { chromium } = require(require.resolve('playwright-core', { paths: [process.env.BROWSER_TEST_TOOLS] }));
const base = process.env.W3_UI_BASE;
if (!base || !['127.0.0.1','localhost'].includes(new URL(base).hostname)) throw Error('Set a local test URL.');
const root = path.resolve(__dirname, '..'), out = path.join(root, 'docs/evidence/real-cases');
fs.mkdirSync(out, { recursive: true });
const report = { startedAt: new Date().toISOString(), checks: [], pageErrors: [], externalRequests: [] };
function ok(name, value) { assert.ok(value, name); report.checks.push(name); }
(async () => {
  const b = await chromium.launch({ executablePath: process.env.EDGE_PATH, headless: true, args: ['--disable-background-networking'] });
  try {
    const page = await b.newPage({ viewport: { width: 1440, height: 1000 }, locale: 'zh-CN' });
    page.on('pageerror', e => report.pageErrors.push(e.message));
    page.on('request', r => { if (/^https?:/.test(r.url()) && new URL(r.url()).origin !== new URL(base).origin) report.externalRequests.push(r.url()); });
    await page.goto(base+'/');
    await page.locator('.exhibition-card').first().waitFor();
    ok('首屏六个案例包含新增四主题', await page.locator('.exhibition-card').evaluateAll(els => ['61001','61002','61003','61004'].every(id => els.some(el => el.getAttribute('href') === '/exhibitions/'+id))));
    await page.locator('.exhibition-grid').scrollIntoViewIfNeeded();
    await page.locator('.exhibition-card').last().scrollIntoViewIfNeeded();
    await page.evaluate(async () => { await Promise.all([...document.querySelectorAll('.exhibition-card img')].map(i=>i.decode())); });
    ok('首页六张封面均为本地可用图片',await page.locator('.exhibition-card img').evaluateAll(images=>images.length===6 && images.every(i=>i.complete && i.naturalWidth>0 && new URL(i.src).pathname.startsWith('/api/public/media/'))));
    await page.locator('.exhibition-grid').screenshot({path:path.join(out,'six-themes-desktop.png')});
    await page.screenshot({path:path.join(out,'home-six-themes.png'),fullPage:true});
    for (const [id, name] of [[60001,'window'], [60002,'landscape'], [61001,'flowers'], [61002,'coast'], [61003,'weather'], [61004,'birds']]) {
      await page.goto(base+'/exhibitions/'+id);
      await page.locator('.work-card').first().waitFor();
      await page.locator('.footer').scrollIntoViewIfNeeded();
      await page.evaluate(async () => { await Promise.all([...document.images].filter(i => i.loading !== 'lazy' || i.complete).map(i => i.decode().catch(() => {}))); });
      ok(name+' 五件真实作品', await page.locator('.work-card').count()===5);
      ok(name+' 五条馆藏来源', await page.locator('.work-card > .source-link').count()===5);
      ok(name+' 五条 CC0 署名', await page.locator('.work-card > .source-credit').filter({hasText:'CC0'}).count()===5);
      ok(name+' 案例性质说明', (await page.locator('.curatorial-note').innerText()).includes('未实际举办'));
      await page.evaluate(() => window.scrollTo(0, 0));
      await page.screenshot({path: path.join(out, name+'-desktop.png'), fullPage: true});
      const first = page.locator('.artwork-open').first(); await first.click();
      await page.locator('dialog[open]').waitFor();
      ok(name+' 原图预览', await page.locator('dialog[open] img').evaluate(i=>i.complete && i.naturalWidth>0));
      await page.keyboard.press('Escape');
      ok(name+' Escape 关闭且焦点返回', await page.locator('dialog[open]').count()===0 && await first.evaluate(el=>document.activeElement===el));
    }
    for (const width of [320,390,768,1440]) {
      await page.setViewportSize({width,height:900});
      for (const route of ['/guide','/exhibitions/60002','/exhibitions/61003','/exhibitions/61004']) {
        await page.goto(base+route); await page.locator(route==='/guide'?'.guide-steps':'.work-card').first().waitFor();
        ok(width+' '+route+' 无横向溢出', await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      }
      if(width===390) await page.screenshot({path:path.join(out,'birds-mobile.png'),fullPage:true});
    }
    await page.goto(base+'/guide'); ok('七个顺序步骤',await page.locator('.guide-steps > li').count()===7);
    await page.screenshot({path:path.join(out,'guide-desktop.png'),fullPage:true});
    await page.goto(base+'/login'); await page.getByLabel('登录账号',{exact:true}).fill('demo_curator'); await page.getByLabel('密码',{exact:true}).fill(process.env.DEMO_PASSWORD);
    await page.getByRole('button',{name:'登录工作台',exact:true}).click(); await page.waitForURL('**/workspace');
    ok('策展身份为黄静雯', await page.locator('.workspace-heading h1').innerText()==='你好，黄静雯。');
    ok('图文操作入口', await page.locator('.workspace-actions .illustrated-action').count()===2);
    await page.locator('.compact-exhibitions article').first().waitFor();
    await page.screenshot({path:path.join(out,'workspace-desktop.png'),fullPage:true});
    await page.getByRole('link',{name:'筹备我的展览',exact:true}).click(); await page.locator('.show-heading').waitFor();
    await page.getByRole('button',{name:'＋ 新展览',exact:true}).click();
    ok('插画按钮打开真实创建表单', await page.getByRole('heading',{name:'创建展览',exact:true}).isVisible());
    await page.goto(base+'/studio?show=60002'); await page.locator('.show-heading').waitFor();
    await page.screenshot({path:path.join(out,'studio-desktop.png'),fullPage:true});
    for (const width of [320,390,768]) {
      await page.setViewportSize({width,height:900});
      await page.goto(base+'/workspace'); await page.locator('.workspace-actions').waitFor();
      ok(width+' 工作台无横向溢出',await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      if(width===390) await page.screenshot({path:path.join(out,'workspace-mobile.png'),fullPage:true});
    }
    ok('无运行时页面错误',report.pageErrors.length===0); ok('页面不请求境外图片或脚本',report.externalRequests.length===0);
    report.finishedAt=new Date().toISOString(); report.passed=true;
    fs.writeFileSync(path.join(root,'docs/api-test/real-cases-ui-results.json'),JSON.stringify(report,null,2)+'\n');
    console.log(JSON.stringify({passed:true,checks:report.checks.length,output:out}));
  } finally { await b.close(); }
})().catch(e=>{console.error(e);process.exitCode=1;});
