// Browser acceptance against an isolated, seeded instance. Every business write goes through the Vue UI.
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {chromium} = require(require.resolve('playwright-core',{paths:[process.env.BROWSER_TEST_TOOLS]}));
const base=process.env.W3_UI_BASE;
if(!base || !['localhost','127.0.0.1'].includes(new URL(base).hostname))throw Error('Choose a dedicated local UI test URL.');
const project=path.join(__dirname,'..'), doc=path.join(project,'docs'), evidence=path.join(doc,'evidence/week3-ui');
fs.mkdirSync(evidence,{recursive:true});
const report={startedAt:new Date().toISOString(),flow:process.env.W3_FLOW||'incident',checks:[],pageErrors:[],writes:[]};
const anomaly=report.flow==='incident',mobile=!anomaly,tag=Date.now().toString(36),
  title=(anomaly?'暮色采样':'晨光来信')+' · '+tag, venue='纸间展厅 '+tag, work=anomaly?'晚班轮渡':'清晨的第一束光', piece='ED-'+tag;
const asset=name=>path.join(project,'backend/storage/demo',name);
const password=process.env.DEMO_PASSWORD;if(!password)throw Error('Set DEMO_PASSWORD for the dedicated demo accounts.');
let browser, pages={},loanId,showId;
function ok(name,actual){assert.ok(actual,name);report.checks.push(name);}
const button=(p,n)=>p.getByRole('button',{name:n,exact:true});
const field=(p,n)=>p.getByLabel(n,{exact:true});
async function waitText(p,t){await p.getByText(t,{exact:true}).first().waitFor();}
async function submit(p,control,endpoint,expected=200){
  const next=p.waitForResponse(r=>r.url().split('?')[0].endsWith('/api'+endpoint)&&['PATCH','POST','PUT'].includes(r.request().method()));
  await control.click();const response=await next;const result=await response.json();
  report.writes.push({method:response.request().method(),path:endpoint,status:response.status(),code:result.code});
  assert.equal(response.status(),expected,endpoint+' '+JSON.stringify({code:result.code,message:result.message}));
  return result.data;
}
async function pic(p,name){await p.screenshot({path:path.join(evidence,name+'.jpg'),quality:85,animations:'disabled'});}
async function account(key,user){
  const ctx=await browser.newContext({viewport:mobile?{width:390,height:844}:{width:1440,height:970},locale:'zh-CN',timezoneId:'Asia/Shanghai'});
  const p=await ctx.newPage();pages[key]=p;p.setDefaultTimeout(6500);p.on('pageerror',e=>report.pageErrors.push(e.message));
  await p.goto(base+'/login');await field(p,'登录账号').fill(user);await field(p,'密码').fill(password);
  await button(p,'登录工作台').click();await p.waitForURL('**/workspace');
  return p;
}
async function showPage(p){await p.goto(base+'/studio?show='+showId);await p.locator('.show-heading').getByText(title,{exact:true}).waitFor();}
async function loanPage(p){await p.goto(base+'/loans/'+loanId);await p.locator('.ledger li').first().waitFor();}
async function trans(c,op,note){
  const form=c.locator('form').filter({has:c.getByRole('combobox',{name:'操作',exact:true})});
  await form.getByRole('combobox',{name:'操作',exact:true}).selectOption(op);await form.getByLabel('备注',{exact:true}).fill(note);
  const row=await submit(c,form.getByRole('button',{name:'确认操作'}),'/exhibitions/'+showId+'/transitions');await c.waitForTimeout(80);return row;
}
async function loanAction(p,op,label,suffix,extra=async()=>{}){
  await loanPage(p);const form=p.locator('.record-ops form');
  await form.getByRole('combobox',{name:'下一步'}).selectOption(op);
  await form.getByRole('textbox',{name:'处理说明'}).fill(label+' · 现场验收');
  await extra(form);const out=await submit(p,form.getByRole('button',{name:label,exact:true}),suffix.startsWith('/incidents/')?suffix:'/loans/'+loanId+'/'+suffix);
  return out;
}
async function run(){
  browser=await chromium.launch({executablePath:process.env.EDGE_PATH||undefined,headless:true,args:['--disable-background-networking','--no-first-run']});
  const a=await account('admin','demo_admin'), c=await account('curator','demo_curator'), p=await account('owner','demo_provider'), s=await account('staff','demo_staff');
  await a.getByRole('link',{name:'展览协作 ↗'}).click();await button(a,'＋ 新增').click();
  await field(a,'场地名称').fill(venue);await field(a,'城市').fill('杭州');await field(a,'地址').fill('临江路书店');
  const v=await submit(a,button(a,'保存'),'/venues');
  for(const [code,name,x,y,w] of [['A01','北侧小墙',800,800,120],['B02','中央展墙',3600,2400,900],['C03','南侧展墙',6500,4400,900]]){
    await button(a,'＋ 登记').click();await field(a,'编号').fill(code);await field(a,'展位名称').fill(name);
    await field(a,'横坐标（mm）').fill(String(x));await field(a,'纵坐标（mm）').fill(String(y));await field(a,'可用宽度（mm）').fill(String(w));
    await submit(a,button(a,'保存'),'/venues/'+v.id+'/slots');await a.locator('.desk-line').getByText(name,{exact:true}).waitFor();
  }
  ok('管理员从页面维护场地与三个真实展位',true);
  await c.getByRole('link',{name:'展览协作 ↗'}).click();await button(c,'＋ 新展览').click();await field(c,'主题').fill(title);
  await c.getByRole('combobox',{name:'场地',exact:true}).selectOption({label:venue});
  await field(c,'介绍').fill('一场关于城市街景的插画展');await field(c,'公开封面').setInputFiles(asset('artwork-01.png'));
  const show=await submit(c,button(c,'保存展览'),'/exhibitions');showId=show.id;report.showId=showId;
  await c.getByText(/^现场成员 · 已选/).click();await c.getByRole('checkbox',{name:'周望',exact:true}).check();
  await submit(c,button(c,'保存成员'),'/exhibitions/'+showId+'/members');await showPage(c);await trans(c,'PUBLISH','开放公众征集');
  ok('策展人创建展览、绑定封面、分配人员并开放征集',true);
  await p.getByRole('link',{name:'展览协作 ↗'}).click();await button(p,'＋ 新增').click();await field(p,'作品名').fill(work);
  await field(p,'宣传图片').setInputFiles(asset('artwork-02.png'));await p.getByRole('checkbox',{name:/授权公开展示/}).check();
  await submit(p,button(p,'保存'),'/artworks');await button(p,'＋ 登记').click();await field(p,'编号').fill(piece);
  await submit(p,button(p,'保存'),'/exhibits');
  await p.goto(base+'/exhibitions/'+showId);await p.getByRole('link',{name:/申请参加本展/}).click();
  await p.locator('.show-heading').getByText(title,{exact:true}).waitFor();const opt=p.getByRole('combobox',{name:'我的实物'});await opt.selectOption({label:await opt.getByRole('option').filter({hasText:piece}).textContent().then(t=>t.trim())});
  const loan=await submit(p,button(p,'提交申请'),'/loans');loanId=loan.id;report.loanId=loanId;
  ok('提供者从公开展览进入正确活动并提交实物',true);
  await loanAction(c,'APPROVE','批准借展','decisions');
  await showPage(c);await c.getByRole('link',{name:/打开二维布展图/}).click();
  const planUrl=base+'/studio/exhibitions/'+showId+'/plan';
  const old=await c.context().newPage();old.setDefaultTimeout(6500);await old.goto(planUrl);await field(old,'登录账号').fill('demo_curator');await field(old,'密码').fill(password);await button(old,'登录工作台').click();await old.waitForURL(planUrl);await old.locator('.object-ticket').filter({hasText:piece}).click();
  const ticket=c.locator('.object-ticket').filter({hasText:piece});
  await ticket.click();await button(c,'A01 北侧小墙').click();await c.getByRole('alert').filter({hasText:'尺寸超过'}).waitFor();ok('过小展位拒绝，草案未改变',await button(c,'保存方案').isDisabled());
  if(mobile){await button(c,'B02 中央展墙').click();}
  else {await ticket.dragTo(button(c,'B02 中央展墙'));}
  await button(c,'撤销一步').click();ok('撤销单步可恢复到已保存方案',await button(c,'保存方案').isDisabled());
  await ticket.click();await button(c,'B02 中央展墙').click();await field(c,'展签').fill('纸本微喷 · '+work);await field(c,'展签').press('Tab');
  await submit(c,button(c,'保存方案'),'/exhibitions/'+showId+'/layout');await c.getByText(/方案已保存/).first().waitFor();
  await c.reload();await ticket.click();ok('保存后的展签重新读取一致',await field(c,'展签').inputValue()==='纸本微喷 · '+work);
  if(!mobile)await pic(c,'desktop-plan');
  await button(old,'C03 南侧展墙').click();await submit(old,button(old,'保存方案'),'/exhibitions/'+showId+'/layout',409);
  await old.getByRole('heading',{name:'草案与服务器方案'}).waitFor();
  const download = old.waitForEvent('download'); await button(old,'下载草稿副本').click();
  const backup = await download; ok('冲突草稿可以下载 JSON', backup.suggestedFilename().endsWith('.json'));
  await button(old,'载入最新方案并逐项重用修改').click();
  ok('待决冲突不能直接保存',await button(old,'保存方案').isDisabled());
  await button(old,'重用此项').click();
  await submit(old,button(old,'保存方案'),'/exhibitions/'+showId+'/layout');
  await old.getByText(/方案已保存/).first().waitFor();
  ok('旧版返回 409 后能逐项重用并保存新方案',await button(old,'保存方案').isDisabled());await old.close();
  await s.goto(planUrl);await s.locator('.map-mark').first().waitFor();ok('现场成员可以读图但不能保存分配',await button(s,'保存方案').count()===0);
  await showPage(c);await c.getByRole('heading',{name:'开幕准备'}).waitFor();
  ok('开幕缺项关联具体借展和操作入口',await c.locator('.readiness-panel a[href="/loans/'+loanId+'"]').count()>0);
  await loanAction(s,'RECEIVE','入场接收','receipts',form=>form.getByLabel('现场图片（可选）').setInputFiles(asset('artwork-02.png')));
  await loanAction(s,'INSTALL','确认安装','installations');
  await c.goto(planUrl);await ticket.click();ok('已安装实物锁定，展签不可改',await field(c,'展签').isDisabled());
  await showPage(c);await waitText(c,'条件已满足');await trans(c,'MARK_READY','展签与实物已经核对');await showPage(c);await trans(c,'START','正式开幕');
  await showPage(c);await trans(c,'START_DISMANTLING','展览闭幕');
  if(anomaly){
    const incident=await loanAction(s,'REPORT','报告异常','incidents',form=>form.getByLabel('现场图片（可选）').setInputFiles(asset('artwork-02.png')));
    const incidentId=incident.incident.id,records='/incidents/'+incidentId+'/records',reviews='/incidents/'+incidentId+'/reviews';
    await loanAction(s,'ASSIGN','认领处理',records);
    const proposal=form=>form.getByRole('combobox',{name:'交接物况',exact:true}).selectOption('MAINTENANCE');
    await loanAction(s,'SUBMIT_REVIEW','提交复核',records,proposal);
    await loanAction(p,'REVIEW_REJECT','退回处理',reviews);
    await loanAction(s,'SUBMIT_REVIEW','提交复核',records,proposal);
    await loanAction(p,'REVIEW_ACCEPT','认可处置',reviews);
    ok('损伤报告、认领、物主退回和最终复核在页面完成',true);
  }
  await loanAction(s,'REMOVE','确认已撤下','removals');await showPage(c);await trans(c,'END','实物均已撤下');
  await loanAction(s,'RETURN_PREPARE','登记归还交接','return-handovers',form=>form.getByLabel('现场图片（可选）').setInputFiles(asset('artwork-02.png')));
  await loanAction(p,'RETURN_CONFIRM','物主确认归还','return-confirmations');await loanPage(p);
  await p.locator('.comparison-pair img').nth(1).waitFor();await waitText(p,'物主已确认收件');
  const photoInfo=await p.locator('.comparison-pair img').evaluateAll(images=>images.map(i=>({src:i.currentSrc,width:i.naturalWidth})));
  ok('入场与归还分别显示实际带身份下载的图片',photoInfo.length===2&&photoInfo.every(i=>i.src.startsWith('blob:')&&i.width>0));
  await p.locator('.photo-comparison').scrollIntoViewIfNeeded();await pic(p,mobile?'mobile-evidence':'desktop-evidence');
  await showPage(c);ok('单展统计与归还记录一致',await c.locator('.show-numbers div').filter({hasText:'已归还'}).locator('dd').textContent()==='1');
  const other=await account('other','other_provider');await other.goto(base+'/loans/'+loanId);await other.getByText(/没有找到你可以访问的这份/).waitFor();ok('他人单据不可见且没有私有照片',await other.locator('.comparison-pair img').count()===0);
  await a.goto(base+'/workspace');await button(a,'账号权限').click();await field(a,'查询账号').fill('demo_provider');await button(a,'查询账号').click();await waitText(a,'demo_provider · 作品提供者 · 已启用');ok('管理员可检索用户及权限状态',true);
  for(const page of [a,c,p,s]){const size=await page.evaluate(()=>[document.documentElement.clientWidth,document.documentElement.scrollWidth]);ok('视口无整页横向溢出 '+new URL(page.url()).pathname,size[1]<=size[0]+1);}
  ok('所有角色浏览器无未捕获脚本异常',!report.pageErrors.length);
}
(async()=>{try{await run();report.passed=true;}catch(e){report.passed=false;report.failure=e.message;console.error(e.message);
process.exitCode=1;}
finally{report.finishedAt=new Date().toISOString();fs.writeFileSync(path.join(doc,'api-test','week3-browser-'+report.flow+'.json'),JSON.stringify(report,null,2));if(browser)await browser.close();console.log(JSON.stringify({flow:report.flow,passed:report.passed,checks:report.checks.length,writes:report.writes.length}));}})();
