import requests,os,uuid,json,subprocess,re
from pathlib import Path
root=Path(__file__).resolve().parents[1]
base=os.environ['API_BASE_URL']; db=os.environ['TEST_DB']
assert base.startswith('http://127.0.0.1:') and re.fullmatch(r'yiri_w3_[0-9_]+',db)
s=requests.Session();s.trust_env=False; checks=[]; tokens={}
def call(method,path,role=None,body=None,status=200):
 r=s.request(method,base+'/api'+path,json=body,headers={'Authorization':'Bearer '+tokens[role]} if role else {},timeout=15)
 assert r.status_code==status,(path,r.status_code,r.text)
 assert re.fullmatch('[0-9a-f-]{36}',r.headers.get('X-Correlation-Id',''))
 checks.append(dict(path=path,method=method,status=status,passed=True));return r.json()
for role,name in [('a','demo_admin'),('p','demo_provider'),('c','demo_curator')]:tokens[role]=call('POST','/auth/login',body=dict(username=name,password=os.environ['DEMO_PASSWORD']))['data']['accessToken']
for path,role in [('/incidents?status=INVALID','c'),('/incidents?type=INVALID','c'),('/exhibits?conditionStatus=INVALID','p')]:assert call('GET',path,role,status=400)['code']=='VALIDATION_ERROR'
u=call('POST','/auth/register',body=dict(username='audit_'+uuid.uuid4().hex[:12],displayName='审计测试',password=os.environ['DEMO_PASSWORD']),status=201)['data']
# Registration returns user rather than session; never persist credentials.
uid=u.get('id') or u['user']['id']
body=dict(expectedVersion=0,role='STAFF',enabled=True,reason='负责展览现场交接')
cmd=[os.environ['MYSQL_CLIENT'],'--defaults-extra-file='+os.environ['MYSQL_TEST_OPTIONS'],'--database='+db,'--batch','--skip-column-names']
def sql(q,trigger=False):return subprocess.run(cmd+(['--delimiter=//'] if trigger else [])+['-e',q],check=True,capture_output=True,text=True).stdout.strip()
before=sql(f'SELECT CONCAT(role,"/",version) FROM sys_user WHERE id={int(uid)}')
trigger='refine_audit_'+uuid.uuid4().hex[:10]
sql(f"CREATE TRIGGER {trigger} BEFORE INSERT ON user_permission_audit FOR EACH ROW BEGIN IF NEW.target_user_id={int(uid)} THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='audit rollback test'; END IF; END",True)
try:call('PATCH','/users/'+uid,'a',body,500)
finally:sql('DROP TRIGGER '+trigger)
assert sql(f'SELECT CONCAT(role,"/",version) FROM sys_user WHERE id={int(uid)}')==before
checks.append(dict(name='审计写入失败回滚账号角色与版本',passed=True))
call('PATCH','/users/'+uid,'a',body)
a=call('GET','/users/'+uid+'/permission-audits','a')['data']; assert a['total']==1
row=a['records'][0];assert row['beforeRole']=='PROVIDER' and row['afterRole']=='STAFF' and row['reason']==body['reason'] and row['actorId']=='4'
checks.append(dict(name='操作者、前后权限、原因及时间完整',passed=bool(row['occurredAt'])))
call('GET','/users/'+uid+'/permission-audits','p',status=403)
call('PATCH','/users/'+uid,'a',body,409)
assert call('GET','/users/'+uid+'/permission-audits','a')['data']['total']==1
call('GET','/users/'+uid+'/permission-audits?page=0','a',status=400)
for role in ['a','c','p']:
 d=call('GET','/exhibitions?pageSize=10',role)['data'];assert len(d['records'])<=10
 for e in d['records']:
  if e['coverUrl']:
   r=s.get(base+e['coverUrl']);assert r.status_code==200
checks.append(dict(name='分页封面仅返回可公开访问的授权附件',passed=True))
out=root/'docs/api-test/refinement-api-results.json';out.write_text(json.dumps(dict(checks=checks,passed=len(checks)),ensure_ascii=False,indent=2),encoding='utf-8');print(len(checks),'refinement checks passed')
