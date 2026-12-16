const fs=require('node:fs'), path=require('node:path'), assert=require('node:assert/strict');
const{chromium}=require(require.resolve('playwright-core',{paths:[process.env.BROWSER_TEST_TOOLS]}));
const base=process.env.W3_UI_BASE;
if(!base||!['localhost','127.0.0.1'].includes(new URL(base).hostname))throw Error('Use local test UI');
const root=path.resolve(__dirname,'..'), out=path.join(root,'docs/evidence/assistant');fs.mkdirSync(out,{recursive:true});
const checks=[],errors=[],external=[];function ok(name,value=true){assert.ok(value,name);checks.push(name)}
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.EDGE_PATH,headless:true,args:['--use-angle=swiftshader','--enable-unsafe-swiftshader','--disable-background-networking']});
 try {
  const p=await browser.newPage({viewport:{width:1440,height:1000},locale:'zh-CN'});
  p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(/^https?:/.test(r.url())&&new URL(r.url()).origin!==new URL(base).origin)external.push(r.url())});
  await p.goto(base+'/');await p.getByRole('button',{name:'打开小一策展助理',exact:true}).click();
  await p.locator('.assistant-mascot canvas').waitFor();ok('真正 WebGL 画布已加载');
  await p.keyboard.press('Escape');await p.waitForTimeout(100);
  ok('Escape 关闭并返回入口焦点',await p.getByRole('button',{name:'打开小一策展助理',exact:true}).evaluate(e=>e===document.activeElement));
  await p.goto(base+'/login');await p.getByLabel('登录账号',{exact:true}).fill('demo_curator');await p.getByLabel('密码',{exact:true}).fill(process.env.DEMO_PASSWORD);
  await p.getByRole('button',{name:'登录工作台',exact:true}).click();await p.waitForURL('**/workspace');
  await p.goto(base+'/exhibitions/60001');await p.getByRole('button',{name:'打开小一策展助理',exact:true}).click();
  await p.locator('.draft-switch').click();
  await p.locator('.assistant-source').first().waitFor();
  ok('读取真实已批准作品',await p.locator('.assistant-source').count()===5);
  ok('未配置状态明确',await p.locator('.assistant-connection').isVisible());
  ok('未配置不提供虚假生成',await p.getByRole('button',{name:'请小一起草',exact:true}).isDisabled());
  await p.getByRole('button',{name:'暂停动作',exact:true}).click();
  await p.waitForTimeout(150);const still1=await p.locator('.assistant-mascot').screenshot();await p.waitForTimeout(700);const still2=await p.locator('.assistant-mascot').screenshot();ok('暂停后画面保持静止',still1.equals(still2));
  await p.getByRole('button',{name:'开启动作',exact:true}).click();
  await p.getByRole('button',{name:'向小一打招呼',exact:true}).hover();await p.waitForTimeout(700);const moving1=await p.locator('.assistant-mascot').screenshot();await p.waitForTimeout(2000);const moving2=await p.locator('.assistant-mascot').screenshot();ok('招手与收手确实改变三维画面',!moving1.equals(moving2));
  for(const width of [320,390,768,1440]){
   await p.setViewportSize({width,height:900});await p.waitForTimeout(120);
   ok(width+' 助理面板无横向溢出',await p.locator('.assistant-panel').evaluate(e=>e.scrollWidth<=e.clientWidth));
   if(width===390||width===1440)await p.screenshot({path:path.join(out,width===390?'mobile.png':'desktop.png')});
  }
  await p.emulateMedia({reducedMotion:'reduce'});await p.waitForTimeout(100);const reduce1=await p.locator('.assistant-mascot').screenshot();await p.waitForTimeout(500);const reduce2=await p.locator('.assistant-mascot').screenshot();ok('尊重系统减少动态效果',reduce1.equals(reduce2));
  await p.emulateMedia({reducedMotion:'no-preference'});
  // UI response fixtures test edit/preview/accept rendering only. Real persistence is covered by MySQL integration tests.
  await p.getByRole('button',{name:'关闭策展助理',exact:true}).click();
  let captured=null,fixture=null;const context=await p.evaluate(async()=>{const r=await fetch('/api/assistant/exhibitions/60001/context',{headers:{Authorization:'Bearer '+sessionStorage.getItem('yiri.session.token')}});return(await r.json()).data});
  const envelope=data=>JSON.stringify({code:'OK',message:'操作成功',data});
  await p.route('**/api/assistant/status',r=>r.fulfill({contentType:'application/json',body:envelope({configured:true,model:'UI-test-fixture',dailyLimit:20})}));
  await p.route('**/api/assistant/drafts',async r=>{
   if(r.request().method()!=='POST')return r.continue();
   const input=r.request().postDataJSON();await new Promise(resolve=>setTimeout(resolve,350));
   fixture={id:'900000001',exhibitionId:'60001',kind:'PLAN',status:'GENERATED',contextJson:JSON.stringify({...context,sources:context.sources.filter(s=>input.loanIds.includes(s.loanId))}),contentJson:JSON.stringify({title:'界面验收草稿',body:'这是一份仅用于界面流程验收的响应样例。',rationale:'界面测试替身，不是实际模型生成结果。',sourceIds:['60001']})};
   return r.fulfill({contentType:'application/json',body:envelope(fixture)});
  });
  await p.route('**/api/assistant/drafts/900000001/acceptance',async r=>{captured=r.request().postDataJSON();return r.fulfill({contentType:'application/json',body:envelope({...fixture,status:'ACCEPTED',acceptedJson:JSON.stringify(captured)})})});
  await p.getByRole('button',{name:'打开小一策展助理',exact:true}).click();if(await p.locator('.draft-switch').isVisible()) await p.locator('.draft-switch').click();await p.locator('.assistant-source input').first().check();await p.getByLabel('说说你的策展想法',{exact:true}).fill('面向邻里的温柔风景展');
  await p.getByRole('button',{name:'请小一起草',exact:true}).click();await p.getByLabel('展览介绍',{exact:true}).waitFor();
  await p.getByLabel('展览介绍',{exact:true}).fill('人工编辑过的最终文案');await p.getByRole('button',{name:'确认采用为展览介绍',exact:true}).click();await p.locator('.assistant-notice').waitFor();
  ok('界面替身流程传递人工编辑与原版本号',captured.body==='人工编辑过的最终文案'&&captured.expectedVersion===context.exhibition.version);
  ok('采用后提供业务页面入口',await p.getByRole('link',{name:'查看已保存的展览',exact:true}).isVisible());
  ok('没有脚本错误',errors.length===0);ok('运行只请求本地资源',external.length===0);
  fs.writeFileSync(path.join(root,'docs/api-test/assistant-ui-results.json'),JSON.stringify({checks,passed:checks.length,errors,external,scope:'真实登录/资料/3D与响应式；生成和采用展示使用明确的UI替身，实际持久化另见MySQL集成测试'},null,2));
  console.log(JSON.stringify({passed:checks.length,errors,external}));
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exit(1)});
