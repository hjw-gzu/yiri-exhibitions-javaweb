// Read-only checks against the local preview.
const fs=require('node:fs'),assert=require('node:assert/strict'),path=require('node:path');
const base=process.env.W3_UI_BASE;if(!base||!['localhost','127.0.0.1'].includes(new URL(base).hostname))throw Error('Use a local preview');
const out=path.resolve(__dirname,'../docs/evidence/refinement');fs.mkdirSync(out,{recursive:true});
const {chromium}=require(require.resolve('playwright-core',{paths:[process.env.BROWSER_TEST_TOOLS]}));
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.EDGE_PATH,headless:true});
 const page=await browser.newPage({viewport:{width:1440,height:1000},locale:'zh-CN'}), checks=[],errors=[],hosts=new Set();
 page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>{if(r.url().startsWith('http'))hosts.add(new URL(r.url()).hostname)});
 const ok=(name,v)=>{assert.ok(v,name);checks.push(name)};
 try {
 await page.goto(base+'/login');await page.getByLabel('登录账号',{exact:true}).fill('demo_curator');await page.getByLabel('密码',{exact:true}).fill(process.env.DEMO_PASSWORD);await page.getByRole('button',{name:'登录工作台',exact:true}).click();await page.waitForURL('**/workspace');
 await page.goto(base+'/studio?show=1');await page.locator('.loan-register tbody tr').first().waitFor();
 await page.locator('.studio-scenes img,.show-heading img').evaluateAll(imgs=>Promise.all(imgs.map(img=>img.decode())));
 ok('城市素材和展览封面正常加载',await page.locator('.studio-scenes img,.show-heading img').evaluateAll(xs=>xs.every(x=>x.naturalWidth>0)));
 ok('当前展览阶段正确',await page.locator('.show-stages [aria-current=step]').textContent()==='筹备中');
 await page.getByRole('button',{name:'展开全部 9 项待办'}).click();ok('开幕待办可完整展开',await page.locator('.readiness-panel li').count()===9);
 await page.getByRole('button',{name:'收起待办'}).click();ok('开幕待办可收起',await page.locator('.readiness-panel li').count()===4);
 const response=page.waitForResponse(r=>r.url().includes('/api/loans?')&&r.url().includes('status=APPROVED'));
 await page.getByLabel('借展状态',{exact:true}).selectOption('APPROVED'); const data=(await (await response).json()).data;
 await page.waitForFunction(()=>document.querySelectorAll('.loan-register tbody tr').length===2);
 ok('状态筛选由后端分页返回',data.total===2&&data.pageSize===10&&data.records.every(x=>x.status==='APPROVED'));
 const dl=page.waitForEvent('download');await page.getByRole('button',{name:'导出本页 CSV'}).click();const download=await dl;const stream=await download.createReadStream();let csv='';for await (const chunk of stream)csv+=chunk.toString('utf8');ok('CSV只包含当前筛选的2条记录',csv.trim().split('\r\n').length===3&&csv.includes('已批准'));
 await page.getByRole('button',{name:'清单',exact:true}).click();ok('清单视图仍显示筛选记录',await page.locator('.desk-paper > .desk-line').count()===2);
 await page.getByRole('button',{name:'表格',exact:true}).click();
 await page.getByLabel('借展状态',{exact:true}).selectOption('RETURNED');await page.getByText('当前状态下没有借展记录，可切换其他状态。').waitFor();ok('空结果有提示并禁用导出',await page.getByRole('button',{name:'导出本页 CSV'}).isDisabled());
 await page.getByLabel('借展状态',{exact:true}).selectOption('');await page.locator('.loan-register tbody tr').first().waitFor();
 for(const width of [1440,768,390,320]){await page.setViewportSize({width,height:1000});ok('视口无整页横向溢出 '+width,await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));await page.screenshot({path:path.join(out,'studio-'+width+'.png'),fullPage:width===1440});}
 await page.setViewportSize({width:1280,height:900});await page.evaluate(()=>document.body.style.zoom='2');ok('200%缩放无整页横向溢出',await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));await page.evaluate(()=>document.body.style.zoom='1');
 await page.goto(base+'/loans/8');const photo=page.getByRole('button',{name:/放大/}).first();await photo.waitFor();await photo.click();ok('交接照片可放大',await page.locator('dialog[open]').count()===1);await page.keyboard.press('Escape');ok('Escape关闭照片',await page.locator('dialog[open]').count()===0);
 ok('运行时图片与接口无境外域名',Array.from(hosts).every(x=>x==='127.0.0.1'));ok('浏览器无脚本错误',!errors.length);
 fs.writeFileSync(path.resolve(out,'../../api-test/refinement-ui-checks.json'),JSON.stringify({checks,errors,hosts:[...hosts]},null,2));console.log(JSON.stringify({passed:checks.length,errors}));
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exit(1)});
