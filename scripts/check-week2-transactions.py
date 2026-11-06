"""Fault injection is limited to a dedicated local database named yiri_w2_* or yiri_w3_*."""
import concurrent.futures, datetime, importlib.util, json, os, re, subprocess, threading, uuid
from pathlib import Path
spec=importlib.util.spec_from_file_location('acceptance',Path(__file__).with_name('check-week2.py'))
w=importlib.util.module_from_spec(spec);spec.loader.exec_module(w)
env=w.env
db=os.environ['TEST_DB']
if not re.fullmatch(r'yiri_w[23]_[0-9_]+',db):raise ValueError('A dedicated isolated test database is required')
client=os.environ['MYSQL_CLIENT']
config=os.environ['MYSQL_TEST_OPTIONS']
evidence=[]
def sql(statement):
    delimiter=['--delimiter=//'] if statement.startswith('CREATE TRIGGER') else []
    return subprocess.run([client,'--defaults-extra-file='+config,'--database='+db,'--batch','--skip-column-names','--default-character-set=utf8mb4',*delimiter,'-e',statement],check=True,stdout=subprocess.PIPE,encoding='utf-8').stdout.strip()
def proof(name,actual,expected):
    evidence.append({'name':name,'actual':actual,'expected':expected,'passed':actual==expected})
    assert actual==expected,(name,actual,expected)
def post(path,role,body,status=200,code=None):return w.action('专项 '+path,path,role,body,status=status,code=code)
def get(path,role='c'):return w.call('读取 '+path,'GET',path,role)
def mutate_show(show,op,status=200,code=None):
    return post('/exhibitions/'+str(show)+'/transitions','c',dict(action=op,reason='专项验收 '+op,expectedVersion=get('/exhibitions/'+str(show))['version']),status,code)
def command(loan,route,role,body,status=200,code=None):
    return post('/loans/'+str(loan)+'/'+route,role,{'expectedVersion':get('/loans/'+str(loan),role)['version'],**body},status,code)
def fault(name,loan,target,operation):
    trigger='w2qa_'+uuid.uuid4().hex[:15]
    # Controlled SQL error on one specific new test loan, at the log insert near the end of the transaction.
    sql(f"CREATE TRIGGER {trigger} BEFORE INSERT ON state_change_log FOR EACH ROW BEGIN IF NEW.loan_id={loan} AND NEW.to_status='{target}' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='w2 rollback test'; END IF; END")
    try:operation()
    finally:sql('DROP TRIGGER '+trigger)
def race(name,items):
    barrier=threading.Barrier(2)
    def perform(params):
        path,method,role,body=params
        request=w.urllib.request.Request(w.base+'/api'+path,json.dumps(body).encode(),{'Content-Type':'application/json','Authorization':'Bearer '+env[role+'_token'],'X-Request-Id':str(uuid.uuid4())},method=method)
        barrier.wait()
        try:res=w.client.open(request,timeout=15)
        except w.urllib.error.HTTPError as error:res=error
        with res:return {'http':res.status,'code':json.load(res)['code']}
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool: result=list(pool.map(perform,items))
    proof(name,sorted(x['http'] for x in result),[200,409]);return result

def run():
    for role,user in [('p','demo_provider'),('s','demo_staff'),('c','demo_curator'),('a','demo_admin')]:w.login(role,user)
    venue=w.call('专项场地','POST','/venues','a',dict(name='折页展厅',city='杭州',address='季风巷',planWidthMm=9000,planHeightMm=6000))['id']
    slots=[w.call('专项展位','POST',f'/venues/{venue}/slots','a',dict(code='S'+str(i),name='书架 '+str(i),xMm=i*200,yMm=600,maxWidthMm=500,maxHeightMm=500,displayMethod='WALL'))['id'] for i in range(3)]
    art=w.call('专项作品','POST','/artworks','p',dict(title='折页练习',authorName='林照',category='ILLUSTRATION'))['id']
    pieces=[w.call('专项实物','POST','/exhibits','p',dict(artworkId=art,code='TX'+env['run']+str(n),widthMm=250,heightMm=330,displayMethod='WALL'))['id'] for n in range(3)]
    def exhibition(title,delay=0):
        cover=w.call('封面','POST','/files','c',image='EXHIBITION_COVER')['id']
        start=w.today+datetime.timedelta(days=delay);end=start+datetime.timedelta(days=1)
        e=w.call('创建 '+title,'POST','/exhibitions','c',dict(title=title,venueId=venue,entryDate=str(start),openingDate=str(start),closingDate=str(end),returnDueDate=str(end),coverAttachmentId=cover))['id']
        w.call('配置成员','PUT',f'/exhibitions/{e}/members','c',dict(expectedVersion=0,staffUserIds=[env['s_id']]))
        mutate_show(e,'PUBLISH');return e
    a,b=exhibition('折页 · 东墙'),exhibition('折页 · 西墙')
    def approved(e,p):
        s=get('/exhibitions/'+str(e))
        l=post('/loans','p',dict(exhibitionId=e,exhibitId=p,entryDate=s['entryDate'],returnDueDate=s['returnDueDate']))['id']
        command(l,'decisions','c',dict(decision='APPROVE',reason='策展确认'));return l
    one,two,other=approved(a,pieces[0]),approved(a,pieces[1]),approved(b,pieces[2])
    initial_log = sql(f"SELECT COUNT(*) FROM state_change_log WHERE loan_id IN ({int(one)},{int(two)},{int(other)}) "
                      "AND to_status='SUBMITTED' AND actor_id IS NOT NULL AND occurred_at IS NOT NULL AND TRIM(remark)<>''")
    proof('未填申请备注时仍有提交人、操作时间与业务说明', int(initial_log), 3)
    def item(l,s):return dict(loanId=l,slotId=s,labelText='折页练习 / 铅笔与纸')
    def layout(e,items,status=200,code=None):
        old=get(f'/exhibitions/{e}/layout')
        return w.call('布局替换','PUT',f'/exhibitions/{e}/layout','c',dict(expectedLayoutVersion=old['layoutVersion'],items=items),status=status,code=code)
    competition=race('不同展览同时占同一展位',[(f'/exhibitions/{a}/layout','PUT','c',dict(expectedLayoutVersion=0,items=[item(one,slots[0])])),(f'/exhibitions/{b}/layout','PUT','c',dict(expectedLayoutVersion=0,items=[item(other,slots[0])]))])
    proof('失败方方案未部分保存',sorted([len(get(f'/exhibitions/{s}/layout')['items']) for s in [a,b]]),[0,1])
    layout(a,[item(one,slots[1]),item(two,slots[2])]);layout(b,[item(other,slots[0])])
    before=get(f'/exhibitions/{a}/layout')
    layout(a,[{**item(one,slots[1]),'labelText':'新展签'},item(two,slots[0])],409,'RESOURCE_CONFLICT')
    proof('布局第二项冲突，旧分配、展签与版本全部恢复',get(f'/exhibitions/{a}/layout'),before)
    def receive(l):return command(l,'receipts','s',dict(conditionStatus='NORMAL',conditionNote='现场完好'))
    for l in [one,two]:
        receive(l);command(l,'installations','s',dict(reason='实际安装'))
    mutate_show(a,'MARK_READY')
    before=[get(f'/loans/{l}')['version'] for l in (one,two)]
    fault('开展中途失败',two,'ON_DISPLAY',lambda:mutate_show(a,'START',500,'SYSTEM_ERROR'))
    proof('第二件借展日志失败后，两单版本恢复',[get(f'/loans/{l}')['version'] for l in (one,two)],before)
    proof('展览与两件借展全部回滚',[get(f'/exhibitions/{a}')['status'],get(f'/loans/{one}')['status'],get(f'/loans/{two}')['status']],['READY','INSTALLED','INSTALLED'])
    proof('回滚后无开展日志',sql(f"SELECT COUNT(*) FROM state_change_log WHERE loan_id IN ({one},{two}) AND to_status='ON_DISPLAY'"),'0')
    mutate_show(a,'START');mutate_show(a,'START_DISMANTLING')
    command(one,'removals','s',dict(mode='TEARDOWN',reason='撤下确认'))
    hand=command(one,'return-handovers','s',dict(conditionStatus='NORMAL',conditionNote='待收回'))['handoverId']
    field_check=f"SELECT CONCAT_WS('/',l.status,l.version,IFNULL(h.confirmed_by,0),IFNULL(x.current_loan_id,0),x.custodian_user_id) FROM loan_order l JOIN exhibit x ON x.id=l.exhibit_id JOIN handover_record h ON h.id={hand} WHERE l.id={one}"
    before=sql(field_check)
    fault('物主确认中途失败',one,'RETURNED',lambda:command(one,'return-confirmations','p',dict(handoverId=hand,remark='确认'),500,'SYSTEM_ERROR'))
    proof('物主确认失败后交接、版本、保管关系整体回滚',sql(field_check),before)
    version=get(f'/loans/{one}')['version']
    simultaneous=race('归还确认与异常登记竞争',[(f'/loans/{one}/return-confirmations','POST','p',dict(expectedVersion=version,handoverId=hand,remark='收回')),(f'/loans/{one}/incidents','POST','s',dict(expectedVersion=version,type='DAMAGE',description='交接时检查边角'))])
    state=sql(f"SELECT CONCAT(l.status,'/',(SELECT COUNT(*) FROM incident i WHERE i.loan_id=l.id AND i.status<>'CLOSED')) FROM loan_order l WHERE id={one}")
    proof('竞争后只有一种终态',state,'RETURNED/0' if simultaneous[0]['http']==200 else 'EXCEPTION/1')
    # Advance two planned exhibition intervals by the same amount in this isolated fixture
    # to model the passage of three days without changing the system clock.
    future=exhibition('折页 · 下一站',3);nextloan=approved(future,pieces[2]);receive(other)
    sql(f"START TRANSACTION; UPDATE exhibition SET entry_date=DATE_SUB(entry_date,INTERVAL 3 DAY),opening_date=DATE_SUB(opening_date,INTERVAL 3 DAY),closing_date=DATE_SUB(closing_date,INTERVAL 3 DAY),return_due_date=DATE_SUB(return_due_date,INTERVAL 3 DAY) WHERE id IN ({b},{future}); UPDATE loan_order SET entry_date=DATE_SUB(entry_date,INTERVAL 3 DAY),return_due_date=DATE_SUB(return_due_date,INTERVAL 3 DAY) WHERE id IN ({other},{nextloan}); UPDATE resource_reservation SET reserved_date=DATE_SUB(reserved_date,INTERVAL 3 DAY) WHERE loan_id={other} ORDER BY reserved_date; UPDATE resource_reservation SET reserved_date=DATE_SUB(reserved_date,INTERVAL 3 DAY) WHERE loan_id={nextloan} ORDER BY reserved_date; COMMIT;")
    mutate_show(b,'START_DISMANTLING');mutate_show(b,'END')
    command(nextloan,'receipts','s',dict(conditionStatus='NORMAL',conditionNote='下一场接收'),409,'RESOURCE_CONFLICT')
    proof('展览结束仍持有实物，下一场不能接收',sql(f'SELECT current_loan_id FROM exhibit WHERE id={pieces[2]}'),str(other))
    flow=json.loads((w.output/'week2-http-results.json').read_text(encoding='utf-8'));l=int(flow['mainLoan'])
    proof('物主收件后实物归属及物况',sql(f"SELECT CONCAT_WS('/',l.status,IFNULL(x.current_loan_id,0),x.custodian_user_id=l.provider_id,x.condition_status) FROM loan_order l JOIN exhibit x ON x.id=l.exhibit_id WHERE l.id={l}"),'RETURNED/0/1/MAINTENANCE')
    proof('保留已使用的入场日和撤下日档期',sql(f"SELECT COUNT(*) FROM resource_reservation r JOIN loan_order l ON l.id=r.loan_id WHERE l.id={l} AND r.reserved_date=l.entry_date AND r.released_at IS NULL"),'2')
    proof('未来占用已释放',sql(f"SELECT COUNT(*) FROM resource_reservation r JOIN loan_order l ON l.id=r.loan_id WHERE l.id={l} AND r.reserved_date>l.entry_date AND r.released_at IS NULL"),'0')
    proof('展品状态日志有操作人与备注',sql(f"SELECT COUNT(*) FROM state_change_log WHERE loan_id={l} AND (actor_id IS NULL OR remark='' OR occurred_at IS NULL)"),'0')
if __name__=='__main__':
    try:run()
    finally:
        (w.output/'week2-transaction-results.json').write_text(json.dumps({'at':datetime.datetime.now().astimezone().isoformat(),'checks':evidence,'http':w.trace},ensure_ascii=False,indent=2),encoding='utf-8')
        print('Database and concurrency checks:',sum(x['passed'] for x in evidence),'/',len(evidence))
