const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const {chromium}=require(require.resolve('playwright-core',{paths:[process.env.BROWSER_TEST_TOOLS]}));
const root=path.resolve(__dirname,'..'),base=process.env.W3_UI_BASE;
if(!base||!['127.0.0.1','localhost'].includes(new URL(base).hostname))throw Error('Use a local test URL.');
const out=path.join(root,'docs/evidence/editorial-motion');fs.mkdirSync(out,{recursive:true});
const report={date:new Date().toISOString(),checks:[],pageErrors:[],externalRequests:[]};
const ok=(name,result)=>{assert.ok(result,name);report.checks.push(name)};
const settle=async p=>{
  await p.waitForTimeout(100);
  await p.waitForFunction(()=>!document.querySelector('.folio-page-enter-active,.folio-page-leave-active') &&
    [...(document.querySelector('.folio-stage')?.getAnimations()||[])].every(a=>a.playState!=='running'),{},{timeout:5000});
};
(async()=>{
const browser=await chromium.launch({executablePath:process.env.EDGE_PATH,headless:true,args:['--disable-background-networking','--use-angle=swiftshader','--enable-unsafe-swiftshader']});
const p=await browser.newPage({viewport:{width:1440,height:1050},locale:'zh-CN'});p.setDefaultTimeout(12000);
await p.addInitScript(()=>{
  window.__exhibitionTransitions={started:0,ready:0,finished:0,errors:[]};
  if(typeof document.startViewTransition!=='function')return;
  const native=document.startViewTransition.bind(document);
  document.startViewTransition=callback=>{
    const state=window.__exhibitionTransitions;state.started++;
    const transition=native(callback);
    transition.ready.then(()=>state.ready++,e=>state.errors.push(e.message));
    transition.finished.then(()=>state.finished++,()=>state.finished++);
    return transition;
  };
});
p.on('pageerror',e=>report.pageErrors.push(e.message));p.on('request',r=>{if(/^https?:/.test(r.url())&&new URL(r.url()).origin!==base)report.externalRequests.push(r.url())});
try{
await p.goto(base);await p.locator('.exhibition-card').first().waitFor();await settle(p);
const sceneY=await p.locator('.print-desk').evaluate(e=>e.getBoundingClientRect().top+scrollY);
await p.evaluate(y=>scrollTo({top:y-114,behavior:'instant'}),sceneY);await p.waitForTimeout(300);
const closed=await p.locator('.folio-sheets').evaluate(e=>getComputedStyle(e).transform);
const startTop=await p.locator('.hero-grid').evaluate(e=>e.getBoundingClientRect().top);
await p.screenshot({path:path.join(out,'scene-closed-desktop.png')});
await p.evaluate(y=>scrollTo({top:y+260,behavior:'instant'}),sceneY);await p.waitForTimeout(350);
ok('滚动确实展开纸页',await p.locator('.print-desk').evaluate(e=>Number(e.style.getPropertyValue('--desk-open'))>.4));
ok('主画面具有明显的空间变化',closed!==await p.locator('.folio-sheets').evaluate(e=>getComputedStyle(e).transform));
ok('滚动场景在同一屏连续呈现',Math.abs(startTop-await p.locator('.hero-grid').evaluate(e=>e.getBoundingClientRect().top))<3);
ok('相邻展览封面可展开',await p.locator('.folio-companion').count()===3);
const stage=await p.locator('.folio-stage').boundingBox();await p.mouse.move(stage.x+stage.width*.63,stage.y+stage.height*.38);
ok('鼠标驱动真实三维倾斜',await p.locator('.print-desk').evaluate(e=>Math.abs(parseFloat(e.style.getPropertyValue('--desk-ry')))>0));
await p.screenshot({path:path.join(out,'scene-open-desktop.png')});
await p.mouse.move(10,10);
ok('展册包含六个真实展览',await p.locator('.folio-thumbnails button').count()===6);
const first=await p.locator('.folio-page').getAttribute('href');
await p.getByRole('button',{name:'翻阅下一场展览',exact:true}).click();
ok('鼠标翻页确实有纸页过渡',await p.locator('.folio-page-enter-active').count()>0);await settle(p);
const second=await p.locator('.folio-page').getAttribute('href');ok('翻页更新到另一场展览',first!==second);
ok('缩略图选中与页码一致',await p.locator('.folio-thumbnails button').nth(1).getAttribute('aria-pressed')==='true'&&(await p.locator('.folio-page-number').innerText()).includes('02'));
await p.getByRole('button',{name:'翻阅下一场展览',exact:true}).click();await p.getByRole('button',{name:'翻阅下一场展览',exact:true}).click();await p.getByRole('button',{name:'翻阅上一场展览',exact:true}).click();await settle(p);
ok('快速翻阅后没有残留页面',await p.locator('.folio-page').count()===1);
const next=p.getByRole('button',{name:'翻阅下一场展览',exact:true});await next.focus();await p.keyboard.press('Enter');
ok('键盘翻阅采用即时切换',await p.locator('.exhibition-folio').evaluate(e=>e.classList.contains('folio-instant')));await settle(p);
ok('键盘翻页保留焦点',await next.evaluate(e=>e===document.activeElement));
await p.locator('.folio-thumbnails button').first().click();await settle(p);
await p.locator('.exhibition-grid').scrollIntoViewIfNeeded();await p.locator('.exhibition-card').last().scrollIntoViewIfNeeded();
await p.evaluate(async()=>{await Promise.all([...document.querySelectorAll('.exhibition-card img')].map(i=>i.decode()))});
ok('六张列表图均可读取',await p.locator('.exhibition-card img').evaluateAll(xs=>xs.length===6&&xs.every(i=>i.naturalWidth>0)));
ok('阅读位置细线实时更新',await p.evaluate(()=>Number(document.documentElement.style.getPropertyValue('--reading-progress'))>0));
await p.evaluate(()=>scrollTo(0,0));await settle(p);
await p.screenshot({path:path.join(out,'home-desktop.png'),fullPage:true});
await p.locator('.exhibition-folio').screenshot({path:path.join(out,'folio-desktop.png')});
const lead=await p.locator('.exhibition-card').first().boundingBox(),small=await p.locator('.exhibition-card').nth(1).boundingBox();
ok('桌面目录主图形成两列跨页构图',lead.width>small.width*1.9&&lead.height>small.height*1.8);
await p.locator('#exhibitions').evaluate(e=>scrollTo({top:e.getBoundingClientRect().top+scrollY-124,behavior:'instant'}));
await p.screenshot({path:path.join(out,'catalogue-desktop.png')});
const search=p.getByRole('textbox',{name:'搜索展览主题',exact:true});await search.fill('海岸来信');await p.getByRole('button',{name:'搜索展览',exact:true}).click();await p.locator('.exhibition-card').first().waitFor();
ok('搜索仍返回真实匹配记录',await p.locator('.exhibition-card').count()===1&&(await p.locator('.exhibition-card h3').innerText()).includes('海岸来信'));
ok('搜索结果恢复紧凑网格',await p.locator('.catalogue-curated').count()===0);
ok('搜索不丢失展册数据',await p.locator('.folio-thumbnails button').count()===6);
await search.fill('不会存在的展览abcdef');await p.getByRole('button',{name:'搜索展览',exact:true}).click();await p.getByRole('heading',{name:'没有找到符合条件的展览',exact:true}).waitFor();ok('空搜索状态正常',true);
await search.fill('');await p.getByRole('button',{name:'搜索展览',exact:true}).click();await p.locator('.exhibition-card').first().waitFor();
const initialCard=await p.locator('.exhibition-card').first().getAttribute('href');await p.getByRole('button',{name:'下一页 →',exact:true}).click();await p.waitForFunction(x=>document.querySelector('.exhibition-card')?.getAttribute('href')!==x,initialCard);ok('列表分页正常',true);
for(const width of [320,390,768,1024,1440]){
await p.setViewportSize({width,height:900});await p.goto(base);await p.locator('.folio-thumbnails button').first().waitFor();await settle(p);
ok(width+' 首页无横向溢出',await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
if(width===768){const a=await p.locator('.exhibition-card').first().boundingBox(),z=await p.locator('.exhibition-card').last().boundingBox(),g=await p.locator('.exhibition-grid').boundingBox();ok('平板首尾展览满幅排版无孤列',Math.abs(a.width-g.width)<2&&Math.abs(z.width-g.width)<2)}
if(width===390){const a=await p.locator('.exhibition-card').first().boundingBox(),b=await p.locator('.exhibition-card').nth(1).boundingBox();ok('手机目录恢复单列阅读',Math.abs(a.width-b.width)<2)}
await p.getByRole('button',{name:'翻阅下一场展览',exact:true}).click();await settle(p);ok(width+' 展册按钮可用',await p.locator('.folio-page').count()===1);
if(width===390){await p.evaluate(()=>{document.activeElement?.blur();scrollTo({top:0,behavior:'instant'})});await settle(p);await p.screenshot({path:path.join(out,'home-mobile.png'),fullPage:true});await p.getByRole('button',{name:'菜单',exact:false}).click();ok('手机导航可展开',await p.locator('#main-nav').evaluate(e=>e.classList.contains('open')));await p.getByRole('button',{name:'关闭',exact:false}).first().click()}
await p.goto(base+'/exhibitions/61004');await p.locator('.work-card').first().waitFor();ok(width+' 作品页无横向溢出',await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
}
await p.setViewportSize({width:1440,height:1050});await p.goto(base+'/exhibitions/61004');await p.locator('.artwork-open').first().click();await p.locator('.artwork-viewer[open]').waitFor();
ok('作品大图仍可打开',await p.locator('.artwork-viewer[open] img').evaluate(i=>i.complete&&i.naturalWidth>0));await p.keyboard.press('Escape');ok('Escape 关闭大图',await p.locator('.artwork-viewer[open]').count()===0);
await p.emulateMedia({reducedMotion:'reduce'});await p.goto(base);await p.locator('.folio-thumbnails button').first().waitFor();await p.getByRole('button',{name:'翻阅下一场展览',exact:true}).click();
ok('减少动态时翻页无空间动画',await p.locator('.folio-page').last().evaluate(e=>getComputedStyle(e).transitionDuration==='0s'));
ok('减少动态时取消滚动停驻',await p.locator('.hero-grid').evaluate(e=>getComputedStyle(e).position!=='sticky'));
await p.emulateMedia({reducedMotion:'no-preference'});
await p.setViewportSize({width:1440,height:1050});await p.goto(base);await p.locator('.exhibition-card').first().waitFor();await settle(p);
const detailPath=await p.locator('.exhibition-card').first().getAttribute('href');let detailCalls=0;
const countDetail=r=>{if(r.url()===base+'/api/public'+detailPath)detailCalls++};p.on('request',countDetail);
await p.locator('.exhibition-card').first().click();await p.waitForURL(base+detailPath);await p.waitForFunction(()=>window.__exhibitionTransitions.finished===1);
ok('封面到详情的共享画面动画实际执行',await p.evaluate(()=>window.__exhibitionTransitions.ready===1&&window.__exhibitionTransitions.errors.length===0));
ok('进入详情只读取一次公开数据',detailCalls===1);p.off('request',countDetail);
ok('进入后标题获得阅读焦点',await p.locator('.detail-title h1').evaluate(e=>document.activeElement===e));
ok('详情封面落在当前可见区域',await p.locator('.detail-cover').evaluate(e=>{const b=e.getBoundingClientRect();return b.top>90&&b.top<innerHeight-100}));
ok('页面切换后清理过渡状态',await p.evaluate(()=>!document.documentElement.dataset.pageTransition&&!document.querySelector('[style*="view-transition-name"]')));
await p.screenshot({path:path.join(out,'exhibition-arrival-desktop.png')});
await p.getByRole('link',{name:'← 返回展览',exact:true}).click();await p.locator('.exhibition-card').first().waitFor();ok('详情返回目录仍可继续浏览',await p.locator('.exhibition-card').count()===6);
await p.goto(base);await p.locator('.folio-thumbnails button').first().waitFor();await settle(p);
await p.getByRole('button',{name:'翻阅下一场展览',exact:true}).click();await settle(p);const folioTitle=await p.locator('.floating-caption h2').innerText();
await p.locator('.floating-caption .circle-link').click();await p.locator('.detail-title h1').waitFor();await p.waitForFunction(()=>window.__exhibitionTransitions.finished===1);
ok('展册进入对应展览并连续展开',await p.locator('.detail-title h1').innerText()===folioTitle&&await p.evaluate(()=>window.__exhibitionTransitions.ready===1));
await p.goto(base);await p.locator('.exhibition-card').first().waitFor();await p.locator('.exhibition-card').first().focus();await p.keyboard.press('Enter');await p.locator('.detail-title h1').waitFor();
ok('键盘进入详情即时导航且移交焦点',await p.evaluate(()=>window.__exhibitionTransitions.started===0&&document.activeElement?.tagName==='H1'));
await p.goto(base);await p.locator('.exhibition-card').first().waitFor();await p.evaluate(()=>document.startViewTransition=undefined);await p.locator('.exhibition-card').first().click();await p.locator('.work-card').first().waitFor();ok('不支持共享动画的浏览器仍可正常进入',await p.locator('.detail-title h1').count()===1);
await p.emulateMedia({reducedMotion:'reduce'});await p.goto(base);await p.locator('.exhibition-card').first().waitFor();await p.locator('.exhibition-card').first().click();await p.locator('.work-card').first().waitFor();ok('减少动态时进入详情无过渡动画',await p.evaluate(()=>window.__exhibitionTransitions.started===0));await p.emulateMedia({reducedMotion:'no-preference'});
await p.goto(base);await p.locator('.exhibition-card').first().waitFor();let attempts=0;const prefetchUrl=base+'/api/public'+detailPath;
await p.route(prefetchUrl,async route=>{if(++attempts===1)await route.fulfill({status:503,contentType:'application/json',body:JSON.stringify({code:'TEST_UNAVAILABLE',message:'temporary test error'})});else await route.continue()});
await p.locator('.exhibition-card').first().click();await p.locator('.work-card').first().waitFor();ok('预取失败自动恢复普通导航',attempts===2&&await p.locator('.detail-title h1').count()===1);await p.unroute(prefetchUrl);
await p.goto(base);await p.locator('.exhibition-card').first().waitFor();const popupEvent=p.context().waitForEvent('page');await p.locator('.exhibition-card').first().click({modifiers:['Control']});const popup=await popupEvent;await popup.locator('.detail-title h1').waitFor();ok('修饰键保留在新标签打开的原生行为',new URL(p.url()).pathname==='/'&&new URL(popup.url()).pathname===detailPath);await popup.close();
await p.goto(base+'/login');await p.getByLabel('登录账号',{exact:true}).fill('demo_curator');await p.getByLabel('密码',{exact:true}).fill(process.env.DEMO_PASSWORD);await p.getByRole('button',{name:'登录工作台',exact:true}).click();await p.waitForURL('**/workspace');ok('真实登录与工作台正常',await p.locator('.workspace-heading h1').innerText()==='你好，黄静雯。');
await p.screenshot({path:path.join(out,'workspace-desktop.png'),fullPage:true});
await p.goto(base+'/exhibitions/60001');await p.getByRole('button',{name:'打开小一策展助理',exact:true}).click();await p.locator('.assistant-source').first().waitFor();ok('小一读取真实作品',await p.locator('.assistant-source').count()===5);await p.locator('.assistant-mascot canvas').waitFor();ok('小一三维画布正常',true);await p.keyboard.press('Escape');ok('小一可键盘关闭',await p.locator('.assistant-panel[open]').count()===0);
await p.goto(base+'/studio?show=60001');await p.locator('.show-heading').waitFor();await p.getByRole('button',{name:'＋ 新展览',exact:true}).click();ok('创建展览表单仍可用',await p.getByRole('heading',{name:'创建展览',exact:true}).isVisible());
ok('没有页面脚本错误',report.pageErrors.length===0);ok('没有境外运行资源请求',report.externalRequests.length===0);report.passed=true;
}finally{fs.writeFileSync(path.join(root,'docs/api-test/editorial-motion-results.json'),JSON.stringify(report,null,2)+'\n');await browser.close()}
console.log(JSON.stringify({passed:true,checks:report.checks.length}));
})().catch(e=>{console.error(e.stack);process.exit(1)});
