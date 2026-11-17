"""HTTP authorization/validation regression; no paid provider requests are made."""
import json, os, pathlib, uuid
from urllib.parse import urlparse
import requests

root = pathlib.Path(__file__).resolve().parents[1]
base = os.environ['API_BASE_URL'].rstrip('/')
assert urlparse(base).hostname in ('127.0.0.1', 'localhost')
session = requests.Session(); session.trust_env = False
checks = []
tokens = {}
def call(method, path, role=None, body=None, status=200):
    headers = {'Authorization':'Bearer '+tokens[role]} if role else {}
    r = session.request(method, base + path, json=body, headers=headers, timeout=15)
    assert r.status_code == status, (path, status, r.status_code, r.text[:250])
    j = r.json(); return j['data'] if status == 200 else j
def ok(name, condition=True):
    assert condition, name
    checks.append(name)
for role, username in [('c','demo_curator'),('p','demo_provider'),('s','demo_staff'),('a','demo_admin')]:
    tokens[role] = call('POST','/auth/login',body={'username':username,'password':os.environ['DEMO_PASSWORD']})['accessToken']
call('GET','/assistant/status',status=401); ok('助理接口要求 JWT')
for role in ['p','s','a']:
    call('GET','/assistant/status',role,status=403);ok(role+' 无策展人权限')
status = call('GET','/assistant/status','c')
ok('配置状态不包含密钥',set(status)=={'configured','model','dailyLimit'})
context=call('GET','/assistant/exhibitions/60001/context','c')
ok('真实关联查询返回本展五件作品',len(context['sources'])==5)
ok('作品来源可核对',all(x['sourceUrl'].startswith('https://clevelandart.org/') for x in context['sources']))
call('GET','/assistant/exhibitions/999999999/context','c',status=404);ok('不存在资源返回404')
call('GET','/assistant/drafts?exhibitionId=60001&page=0','c',status=400);ok('非法分页返回400')
call('GET','/assistant/drafts/999999999','c',status=404);ok('不可读取未知草稿')
request={'requestKey':str(uuid.uuid4()),'exhibitionId':'60001','kind':'PLAN','loanIds':['60001'],'instruction':'测试，不调用外部模型'}
for change in [{'kind':'EXECUTE'},{'instruction':''},{'loanIds':[]},{'requestKey':'not-uuid'},{'loanIds':['60001','60001']},{'loanIds':['60006']}]:
    call('POST','/assistant/drafts','c',{**request,**change},status=400);ok('拒绝非法输入 '+str(list(change)))
for role in ['p','s','a']:
    call('POST','/assistant/drafts',''+role,request,status=403);ok(role+' 不能生成')
if not status['configured']:
    before=call('GET','/assistant/drafts?exhibitionId=60001','c')['total']
    result=call('POST','/assistant/drafts','c',request,status=503)
    ok('未配置返回明确错误',result['code']=='AI_NOT_CONFIGURED')
    ok('不伪造生成历史',before==call('GET','/assistant/drafts?exhibitionId=60001','c')['total'])
ok('AI不可用时主系统健康',call('GET','/health')['status']=='UP')
report={'scope':'真实 HTTP 权限、参数、未配置回退；未调用收费模型','checks':checks,'passed':len(checks)}
(root/'docs/api-test/assistant-http-results.json').write_bytes(json.dumps(report,ensure_ascii=False,indent=2).encode())
print(json.dumps({'passed':len(checks),'liveModelCalled':False},ensure_ascii=False))
