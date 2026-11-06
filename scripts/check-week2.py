"""Week 2 acceptance. Use only a disposable, seeded local instance."""
from pathlib import Path
import concurrent.futures, datetime, json, os, re, threading, uuid
import urllib.parse, urllib.request, urllib.error

project = Path(__file__).resolve().parents[1]
base = os.environ.get('API_BASE_URL','http://127.0.0.1:18090').rstrip('/')
if urllib.parse.urlsplit(base).hostname not in ('127.0.0.1','localhost','::1'):
    raise ValueError('Use a dedicated local test instance.')
output = project/'docs/api-test'
client = urllib.request.build_opener(urllib.request.ProxyHandler({}))
today = datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).date()
env = {'base_url':base,'demo_password':os.environ['DEMO_PASSWORD'],'run':uuid.uuid4().hex[:10],
       'today':today.isoformat(),'end':(today+datetime.timedelta(days=1)).isoformat()}
trace, items = [], []
photo=next((project/'backend/storage/demo').glob('*.png'))

def call(title,method,path,role=None,body=None,status=200,capture=None,code=None,image=None,command=False):
    def expand(s): return re.sub(r'{{(\w+)}}',lambda m:str(env[m[1]]),s)
    template='{{base_url}}/api'+path
    header={'Accept':'application/json'}
    actual=dict(header)
    if role:
        header['Authorization']='Bearer {{'+role+'_token}}'
        actual['Authorization']=expand(header['Authorization'])
    if command:
        header['X-Request-Id']='{{$guid}}'
        actual['X-Request-Id']=str(uuid.uuid4())
    raw=None
    request={'method':method,'url':template}
    if image:
        sep=uuid.uuid4().hex
        actual['Content-Type']='multipart/form-data; boundary='+sep
        raw=(f'--{sep}\r\nContent-Disposition: form-data; name="intendedPurpose"\r\n\r\n{image}\r\n'
             f'--{sep}\r\nContent-Disposition: form-data; name="file"; filename="work.png"\r\nContent-Type: image/png\r\n\r\n').encode()+photo.read_bytes()+f'\r\n--{sep}--\r\n'.encode()
        request['body']={'mode':'formdata','formdata':[{'key':'intendedPurpose','value':image,'type':'text'},{'key':'file','src':photo.relative_to(project).as_posix(),'type':'file'}]}
    elif body is not None:
        header['Content-Type']=actual['Content-Type']='application/json'
        payload=json.dumps(body,ensure_ascii=False)
        raw=expand(payload).encode()
        request['body']={'mode':'raw','raw':payload,'options':{'raw':{'language':'json'}}}
    request['header']=[{'key':k,'value':v} for k,v in header.items()]
    checks=[f"pm.test('HTTP {status}',()=>pm.response.to.have.status({status}));",
            f"pm.test('业务码',()=>pm.expect(pm.response.json().code).to.eql('{code or 'OK'}'));"]
    for k,field in (capture or {}).items():
        checks.append("pm.collectionVariables.set('"+k+"',pm.response.json()."+field+");")
    items.append({'name':title,'request':request,'event':[{'listen':'test','script':{'type':'text/javascript','exec':checks}}]})
    try: response=client.open(urllib.request.Request(expand(template),raw,actual,method=method),timeout=20)
    except urllib.error.HTTPError as err: response=err
    with response:
        result=json.load(response); ok=response.status==status and result.get('code')==(code or 'OK')
        trace.append({'name':title,'method':method,'path':expand(path),'http':response.status,'code':result.get('code'),'passed':ok})
        if not ok: raise AssertionError(f"{title}: {response.status} {result.get('code')} {result.get('message')}")
    for k,field in (capture or {}).items():
        value=result
        for part in field.split('.'): value=value[part]
        env[k]=str(value)
    return result['data']

def login(role,username):call('登录 '+username,'POST','/auth/login',body={'username':username,'password':'{{demo_password}}'},capture={role+'_token':'data.accessToken',role+'_id':'data.user.id'})
def action(title,path,actor,body,**options):return call(title,'POST',path,actor,body,command=True,**options)
def show_action(name,action_name,**kw):
    return action(name,'/exhibitions/{{show}}/transitions','c',{'expectedVersion':'{{sv}}','action':action_name,'reason':name},**kw)
def loan_action(name,route,actor,extra=None,**kw):
    return action(name,'/loans/{{loan}}/'+route,actor,{'expectedVersion':'{{lv}}',**(extra or {'reason':name})},**kw)
lv={'lv':'data.version'}
sv={'sv':'data.version'}

def run():
    call('健康','GET','/health')
    for role,account in [('a','demo_admin'),('p','demo_provider'),('c','demo_curator'),('s','demo_staff'),('other','other_provider')]:login(role,account)
    venue=dict(name='街角试验展厅 {{run}}',city='杭州',address='册页巷 9 号',description='微展览验收场地',planWidthMm=8000,planHeightMm=6000)
    call('普通账号不能新建场地','POST','/venues','p',venue,403,code='FORBIDDEN')
    call('新建场地','POST','/venues','a',venue,capture={'venue':'data.id'})
    call('更改场地名称','PATCH','/venues/{{venue}}','a',{**venue,'expectedVersion':0})
    call('场地列表','GET','/venues?keyword={{run}}','c')
    call('场地详情','GET','/venues/{{venue}}','c')
    slot=dict(code='W1',name='入口墙',xMm=200,yMm=300,maxWidthMm=800,maxHeightMm=600,displayMethod='WALL')
    call('新增展位','POST','/venues/{{venue}}/slots','a',slot,capture={'slot':'data.id'})
    call('更改展位','PATCH','/slots/{{slot}}','a',{**slot,'expectedVersion':0})
    call('查询档期','GET','/venues/{{venue}}/slots?fromDate={{today}}&toDate={{end}}','c')
    art=dict(title='转角的光 {{run}}',authorName='演示作者',category='ILLUSTRATION',description='原作微喷')
    call('上传宣传图','POST','/files','p',image='ARTWORK_PROMO',capture={'photo':'data.id'})
    call('登记作品','POST','/artworks','p',{**art,'promoAttachmentId':'{{photo}}','publicConsent':True},capture={'art':'data.id'})
    call('编辑自己的作品','PATCH','/artworks/{{art}}','p',{**art,'expectedVersion':0})
    call('作品列表','GET','/artworks','p')
    call('作品详情','GET','/artworks/{{art}}','p')
    call('不可读取其他物主的新作','GET','/artworks/{{art}}','other',status=404,code='NOT_FOUND')
    piece=dict(artworkId='{{art}}',code='T-{{run}}',widthMm=350,heightMm=480,displayMethod='WALL',conditionNote='完好')
    call('登记实物','POST','/exhibits','p',piece,capture={'piece':'data.id'})
    call('更新实物','PATCH','/exhibits/{{piece}}','p',{**piece,'expectedVersion':0})
    call('实物可用性清单','GET','/exhibits?freeFrom={{today}}&freeTo={{end}}','p')
    call('实物详情','GET','/exhibits/{{piece}}','p')
    for version,state in [(1,'MAINTENANCE'),(2,'NORMAL')]:
        call('物主记录物况 '+state,'POST','/exhibits/{{piece}}/condition-records','p',{'expectedVersion':version,'targetCondition':state,'reason':'包装维护'})
    show=dict(title='转角的光 {{run}}',venueId='{{venue}}',entryDate='{{today}}',openingDate='{{today}}',closingDate='{{end}}',returnDueDate='{{end}}',introduction='书店橱窗里的城市插画')
    def new_show():
        call('上传展览封面','POST','/files','c',image='EXHIBITION_COVER',capture={'cover':'data.id'})
        call('创建展览','POST','/exhibitions','c',{**show,'coverAttachmentId':'{{cover}}'},capture={'show':'data.id',**sv})
        call('编辑草稿','PATCH','/exhibitions/{{show}}','c',{**show,'expectedVersion':'{{sv}}'},capture=sv)
        call('指派工作人员','PUT','/exhibitions/{{show}}/members','c',{'expectedVersion':'{{sv}}','staffUserIds':['{{s_id}}']},capture=sv)
        show_action('公开征集','PUBLISH',capture=sv)
    def submit():
        action('提交本人借展','/loans','p',dict(exhibitionId='{{show}}',exhibitId='{{piece}}',entryDate='{{today}}',returnDueDate='{{end}}',note='本人确认借期'),capture={'loan':'data.id',**lv})
    new_show()
    call('公开与业务展览详情','GET','/exhibitions/{{show}}','p')
    submit()
    action('重复提交','/loans','p',dict(exhibitionId='{{show}}',exhibitId='{{piece}}',entryDate='{{today}}',returnDueDate='{{end}}'),status=409,code='DUPLICATE_SUBMISSION')
    loan_action('越权审批','decisions','other',{'decision':'APPROVE','reason':'测试'},status=403,code='FORBIDDEN')
    loan_action('禁止跳过审批接收','receipts','s',{'conditionStatus':'NORMAL','conditionNote':'完好'},status=409,code='STATE_CONFLICT')
    loan_action('批准借展','decisions','c',{'decision':'APPROVE','reason':'同意'},capture=lv)
    loan_action('旧版本审批','decisions','c',{'expectedVersion':0,'decision':'APPROVE','reason':'重复'},status=409,code='VERSION_CONFLICT')
    call('读取展位方案','GET','/exhibitions/{{show}}/layout','c',capture={'layout':'data.layoutVersion'})
    layout={'expectedLayoutVersion':'{{layout}}','items':[{'loanId':'{{loan}}','slotId':'{{slot}}','labelText':'转角的光 · 纸本微喷'}]}
    call('保存展位与展签','PUT','/exhibitions/{{show}}/layout','c',layout)
    call('失效的方案版本','PUT','/exhibitions/{{show}}/layout','c',layout,status=409,code='VERSION_CONFLICT')
    call('上传入场照片','POST','/files','s',image='HANDOVER',capture={'proof':'data.id'})
    loan_action('实际入场','receipts','s',{'conditionStatus':'NORMAL','conditionNote':'框体完好','attachmentIds':['{{proof}}']},capture=lv)
    call('受控交接照片不可公开','GET','/public/media/{{proof}}',status=404,code='NOT_FOUND')
    loan_action('移交策展人保管','custody-transfers','s',{'toUserId':'{{c_id}}','reason':'布展交班'},capture=lv)
    show_action('未安装不能就绪','MARK_READY',status=409,code='BUSINESS_GUARD_FAILED')
    loan_action('实际安装','installations','s',capture=lv)
    call('检查开展条件','GET','/exhibitions/{{show}}/readiness','c')
    show_action('确认就绪','MARK_READY',capture=sv)
    show_action('开展','START',capture=sv)
    call('获取开展后的单据版本','GET','/loans/{{loan}}','p',capture=lv)
    show_action('开始撤展','START_DISMANTLING',capture=sv)
    call('获取撤展后的单据版本','GET','/loans/{{loan}}','p',capture=lv)
    show_action('实物未撤下不能结束','END',status=409,code='BUSINESS_GUARD_FAILED')
    loan_action('现场报告损伤','incidents','s',{'type':'DAMAGE','description':'画框擦痕'},capture={'incident':'data.incident.id','iv':'data.incident.version'})
    call('异常详情','GET','/incidents/{{incident}}','p')
    call('越权读取异常','GET','/incidents/{{incident}}','other',status=404,code='NOT_FOUND')
    call('异常清单','GET','/incidents?exhibitionId={{show}}','c')
    call('获取挂起版本','GET','/loans/{{loan}}','s',capture=lv)
    loan_action('挂起期间实际撤下','removals','s',{'mode':'TEARDOWN','reason':'取下检查'},capture=lv)
    show_action('展览结束实物仍待归还','END',capture=sv)
    def note(title,actor,op,**data):
        action(title,'/incidents/{{incident}}/records',actor,dict(expectedVersion='{{iv}}',action=op,content=title,**data),capture={'iv':'data.incident.version'})
    note('工作人员认领','s','ASSIGN',assignedTo='{{s_id}}')
    note('物主补充情况','p','NOTE')
    note('提交维护方案','s','SUBMIT_REVIEW',resolution='RETURN',resultCondition='MAINTENANCE')
    def review(accepted):
        action('物主认可' if accepted else '物主退回复核','/incidents/{{incident}}/reviews','p',dict(expectedVersion='{{iv}}',expectedLoanVersion='{{lv}}',accepted=accepted,remark='记录处理意见'),capture={'iv':'data.incident.version'})
    review(False)
    note('修订方案','s','SUBMIT_REVIEW',resolution='RETURN',resultCondition='MAINTENANCE')
    review(True)
    call('确认处置后的物况和单据版本','GET','/loans/{{loan}}','p',capture=lv)
    loan_action('登记归还交接','return-handovers','s',{'conditionStatus':'MAINTENANCE','conditionNote':'画框需维护'},capture={'handover':'data.handoverId'})
    call('读取待归还版本','GET','/loans/{{loan}}','p',capture=lv)
    loan_action('工作人员不能代替物主确认','return-confirmations','s',{'handoverId':'{{handover}}','remark':'测试'},status=403,code='FORBIDDEN')
    loan_action('物主确认归还','return-confirmations','p',{'handoverId':'{{handover}}','remark':'已收回'},capture=lv)
    history=call('借展档案时间线','GET','/loans/{{loan}}/timeline?pageSize=100','p')
    changes=[e['action'] for e in reversed(history['records']) if e['kind']=='STATUS']
    for expected in ['SUBMITTED','APPROVED','RECEIVED','INSTALLED','ON_DISPLAY','RETURN_PENDING','EXCEPTION','RETURNED']:
        assert expected in changes,changes
    stats=call('统计与流程对照','GET','/statistics/operations?exhibitionId={{show}}','c')
    assert stats['total']==stats['returned']==1 and stats['openIncidents']==0,stats
    env['main_show'],env['main_loan']=env['show'],env['loan']
    # Plain seven-state path with a second copy and a fresh slot in the same venue.
    call('新开正常流程实物','POST','/exhibits','p',{**piece,'code':'N-{{run}}'},capture={'piece':'data.id'})
    call('另增可用展位','POST','/venues/{{venue}}/slots','a',{**slot,'code':'N2','name':'过道墙'},capture={'next_slot':'data.id'})
    new_show();submit()
    loan_action('正常流程批准','decisions','c',{'decision':'APPROVE','reason':'同意'},capture=lv)
    call('实用后的同日展位仍保留','PUT','/exhibitions/{{show}}/layout','c',{**layout,'expectedLayoutVersion':0},status=409,code='RESOURCE_CONFLICT')
    plan={'expectedLayoutVersion':0,'items':[{'loanId':'{{loan}}','slotId':'{{next_slot}}','labelText':'入口展签'}]}
    call('重新选择可用展位','PUT','/exhibitions/{{show}}/layout','c',plan)
    call('其他物主上传临时文件','POST','/files','other',image='ARTWORK_PROMO',capture={'unrelated':'data.id'})
    loan_action('他人附件触发交接写入回滚','receipts','s',{'conditionStatus':'NORMAL','conditionNote':'测试回滚','attachmentIds':['{{unrelated}}']},status=409,code='FILE_BINDING_CONFLICT')
    untouched=call('失败后无交接、版本未变','GET','/loans/{{loan}}','c')
    assert untouched['status']=='APPROVED' and not untouched['handovers'] and untouched['version']==int(env['lv'])
    loan_action('重新接收成功','receipts','s',{'conditionStatus':'NORMAL','conditionNote':'包装完好'},capture=lv)
    call('不得移除保管人','PUT','/exhibitions/{{show}}/members','c',{'expectedVersion':'{{sv}}','staffUserIds':[]},status=409,code='BUSINESS_GUARD_FAILED')
    loan_action('正常流程安装','installations','s',capture=lv)
    call('已安装不能从布局中移除','PUT','/exhibitions/{{show}}/layout','c',{'expectedLayoutVersion':1,'items':[]},status=409,code='BUSINESS_GUARD_FAILED')
    show_action('正常就绪','MARK_READY',capture=sv)
    show_action('正常开幕','START',capture=sv)
    show_action('正常撤展','START_DISMANTLING',capture=sv)
    call('撤展单据最新版本','GET','/loans/{{loan}}','s',capture=lv)
    loan_action('正常流程实际撤下','removals','s',{'mode':'TEARDOWN','reason':'撤展'},capture=lv)
    loan_action('正常流程归还交接','return-handovers','s',{'conditionStatus':'NORMAL','conditionNote':'完好'},capture={'handover':'data.handoverId'})
    call('归还交接后版本','GET','/loans/{{loan}}','p',capture=lv)
    loan_action('正常流程归还结单','return-confirmations','p',{'handoverId':'{{handover}}','remark':'完好收回'},capture=lv)
    show_action('正常结束','END',capture=sv)
    normal=call('正常七态时间线','GET','/loans/{{loan}}/timeline?pageSize=100','p')
    assert [e['action'] for e in reversed(normal['records']) if e['kind']=='STATUS']==['SUBMITTED','APPROVED','RECEIVED','INSTALLED','ON_DISPLAY','RETURN_PENDING','RETURNED']
    env['normal_loan']=env['loan']
    # Restore a suspended loan, reposition, then withdraw before opening.
    call('登记恢复流程实物','POST','/exhibits','p',{**piece,'code':'W-{{run}}'},capture={'piece':'data.id'})
    call('登记恢复流程展位','POST','/venues/{{venue}}/slots','a',{**slot,'code':'R3','name':'展签墙'},capture={'restore_slot':'data.id'})
    new_show();submit();loan_action('批准恢复流程借展','decisions','c',{'decision':'APPROVE','reason':'同意'},capture=lv)
    loan_action('恢复流程入场','receipts','s',{'conditionStatus':'NORMAL','conditionNote':'完好'},capture=lv)
    call('保存恢复流程方案','PUT','/exhibitions/{{show}}/layout','c',{'expectedLayoutVersion':0,'items':[{'loanId':'{{loan}}','slotId':'{{restore_slot}}','labelText':'恢复流程展签'}]})
    loan_action('为调位安装','installations','s',capture=lv)
    loan_action('调位撤下','removals','s',{'mode':'REPOSITION','reason':'调整照明'},capture=lv)
    def restore(expected):
        loan_action('挂起 '+expected,'incidents','s',{'type':'OTHER','description':'核对装裱'},capture={'incident':'data.incident.id','iv':'data.incident.version'})
        call('读取挂起版本','GET','/loans/{{loan}}','s',capture=lv)
        note('认领核对','s','ASSIGN',assignedTo='{{s_id}}')
        note('提出按正常物况恢复','s','SUBMIT_REVIEW',resolution='RESTORE',resultCondition='NORMAL')
        review(True)
        restored=call('恢复 '+expected,'GET','/loans/{{loan}}','p',capture=lv)
        assert restored['status']==expected
    restore('RECEIVED')
    call('同一实物重新占用自己的当日原位','PUT','/exhibitions/{{show}}/layout','c',{'expectedLayoutVersion':2,'items':[{'loanId':'{{loan}}','slotId':'{{restore_slot}}','labelText':'恢复原位'}]})
    loan_action('确认重新安装','installations','s',capture=lv);restore('INSTALLED')
    loan_action('提前退展、确认撤下','withdrawals','c',{'reason':'作品另有安排','removalNote':'现场确认撤下'},capture=lv)
    loan_action('提前退展交接','return-handovers','s',{'conditionStatus':'NORMAL','conditionNote':'已包装'},capture={'handover':'data.handoverId'})
    call('提前退展归还版本','GET','/loans/{{loan}}','p',capture=lv)
    loan_action('提前退展物主收件','return-confirmations','p',{'handoverId':'{{handover}}','remark':'已收回'},capture=lv)
    # A separate physical copy allows two simultaneous approvals in overlapping exhibitions.
    call('登记并发专用实物','POST','/exhibits','p',{**piece,'code':'R-{{run}}'},capture={'piece':'data.id'})
    new_show();submit();env['race_a']=env['loan']
    new_show();submit();env['race_b']=env['loan']
    run_race()

def run_race():
    barrier=threading.Barrier(2)
    def approve(loan):
        url=base+'/api/loans/'+loan+'/decisions'
        request=urllib.request.Request(url,json.dumps({'expectedVersion':0,'decision':'APPROVE','reason':'并发档期验收'}).encode(),{'Content-Type':'application/json','Authorization':'Bearer '+env['c_token'],'X-Request-Id':str(uuid.uuid4())})
        barrier.wait()
        try: r=client.open(request,timeout=15)
        except urllib.error.HTTPError as err:r=err
        with r:return {'loan':loan,'http':r.status,'code':json.load(r)['code']}
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool: results=list(pool.map(approve,[env['race_a'],env['race_b']]))
    assert sorted(x['http'] for x in results)==[200,409] and any(x['code']=='RESOURCE_CONFLICT' for x in results),results
    env['winner']=next(x['loan'] for x in results if x['http']==200)
    env['loser']=next(x['loan'] for x in results if x['http']==409)
    trace.append({'name':'两场同时批准同一实物','responses':results,'passed':True})
    loser=call('冲突方保持待确认','GET','/loans/{{loser}}','c');assert loser['version']==0 and loser['status']=='SUBMITTED'
    rollback=call('失败事务无审批历史','GET','/loans/{{loser}}/timeline','c');assert all(x['action']!='APPROVED' for x in rollback['records'])
    action('取消获批借展释放占用','/loans/{{winner}}/cancellations','p',{'expectedVersion':1,'reason':'档期调整'})
    action('释放后另一场重新批准','/loans/{{loser}}/decisions','c',{'expectedVersion':0,'decision':'APPROVE','reason':'档期已释放'})

if __name__=='__main__':
    try:
        run()
    finally:
        (output/'week2-http-results.json').write_text(json.dumps({'at':datetime.datetime.now().astimezone().isoformat(),'cases':trace,'pass':sum(x['passed'] for x in trace),'mainLoan':env.get('main_loan'),'mainExhibition':env.get('main_show'),'winner':env.get('winner'),'loser':env.get('loser')},indent=2,ensure_ascii=False),encoding='utf-8')
        print('HTTP checks:',len(trace),'passed:',sum(x['passed'] for x in trace))
    # Concurrent contenders are verified by Python. Export the sequential, independently runnable main flow.
    end=next(i for i,item in enumerate(items) if item['name']=='登记并发专用实物')
    prep=["const d=new Date(Date.now()+8*3600000);","pm.collectionVariables.set('today',d.toISOString().slice(0,10));","pm.collectionVariables.set('end',new Date(d.getTime()+86400000).toISOString().slice(0,10));","pm.collectionVariables.set('run',pm.variables.replaceIn('{{$guid}}').slice(0,8));"]
    items[0]['event'].append({'listen':'prerequest','script':{'type':'text/javascript','exec':prep}})
    collection={'info':{'name':'一日策展 · 第二周真实业务','schema':'https://schema.getpostman.com/json/collection/v2.1.0/collection.json'},'variable':[{'key':'base_url','value':'http://127.0.0.1:18090'},{'key':'demo_password','value':''}],'item':items[:end]}
    (output/'week2.postman_collection.json').write_text(json.dumps(collection,indent=2,ensure_ascii=False),encoding='utf-8')
