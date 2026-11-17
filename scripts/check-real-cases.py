"""Validate sourced data and artwork permissions against a disposable local instance."""
import os, json, uuid, hashlib, datetime
from pathlib import Path
from urllib.parse import urlsplit
import requests

root = Path(__file__).resolve().parents[1]
base = os.environ['API_BASE_URL'].rstrip('/')
assert urlsplit(base).hostname in ('127.0.0.1', 'localhost')
session = requests.Session(); session.trust_env = False
report = {'startedAt': datetime.datetime.now().isoformat(timespec='seconds'), 'checks': []}
tokens = {}
def check(name, value):
    assert value, name
    report['checks'].append({'name': name, 'passed': True})
def call(method, path, role=None, body=None, status=200):
    headers = {'Authorization': 'Bearer '+tokens[role]} if role else {}
    response = session.request(method, base+'/api'+path, json=body, headers=headers, timeout=15)
    assert response.status_code == status, (path, response.status_code, response.text[:250])
    return response.json()['data'] if status==200 else response.json()

for role, name in [('p','demo_provider'),('c','demo_curator'),('a','demo_admin'),('o','other_provider')]:
    login=call('POST','/auth/login',body={'username':name,'password':os.environ['DEMO_PASSWORD']})
    tokens[role]=login['accessToken']
    if role=='c': check('真实策展姓名',login['user']['displayName']=='黄静雯')
sources=json.loads((root/'docs/real-artwork-sources.json').read_text(encoding='utf-8'))
sources+=json.loads((root/'docs/real-artwork-sources-v2.json').read_text(encoding='utf-8'))
works=[]
for show in sorted({record['exhibitionId'] for record in sources}):
    row=call('GET','/public/exhibitions/'+str(show))
    check(str(show)+' 公开五件作品',len(row['artworks'])==5)
    check(str(show)+' 业务案例明确标注','未实际举办' in row['introduction'])
    works.extend(row['artworks'])
for record in sources:
    work=next(w for w in works if w['id']==str(record['artworkId']))
    check(record['titleZh']+' 题名作者来源一致',work['title']==record['titleZh'] and work['authorName']==record['authorZh'] and work['sourceUrl']==record['sourceUrl'] and work['category']==record.get('category','PAINTING'))
    check(record['titleZh']+' 本地原图校验',hashlib.sha256((root/record['localFile']).read_bytes()).hexdigest()==record['sha256'])
    assert work['promoUrl'].startswith('/api/public/media/')
    image=session.get(base+work['promoUrl'],timeout=15)
    check(record['titleZh']+' 后端返回真实原图',image.status_code==200 and hashlib.sha256(image.content).hexdigest()==record['sha256'])
    check(record['titleZh']+' 持久化来源字段',call('GET','/artworks/'+work['id'],'p')['sourceCredit']==record['sourceCredit'])
    call('GET','/artworks/'+work['id'],'o',status=404)
check('他人不能取得三十件作品管理资料',True)
body={'title':'来源字段验收 '+uuid.uuid4().hex[:8],'authorName':'测试作者','category':'PAINTING','description':'接口验收数据','sourceUrl':'https://www.clevelandart.org/art/1966.367','sourceCredit':'CC0 来源记录测试'}
created=call('POST','/artworks','p',body)
check('绘画与来源字段可创建并持久化',created['sourceUrl']==body['sourceUrl'] and created['sourceCredit']==body['sourceCredit'])
patch={**body,'expectedVersion':created['version']}
call('PATCH','/artworks/'+str(created['id']),'o',patch,status=404)
call('PATCH','/artworks/'+str(created['id']),'a',{**patch,'sourceCredit':'管理员越权改写'},status=409)
check('来源编辑保持所有权和管理员限制',True)
for bad in ['javascript:alert(1)','http://example.com','https://example.com/<script>']:
    error=call('POST','/artworks','p',{**body,'sourceUrl':bad},status=400)
    check('拒绝不合法来源地址 '+bad.split(':')[0],error['code']=='VALIDATION_ERROR')
legacy={k:v for k,v in patch.items() if k not in ('sourceUrl','sourceCredit')}
updated=call('PATCH','/artworks/'+str(created['id']),'p',legacy)
check('旧版请求省略来源时保留原值',updated['sourceUrl']==body['sourceUrl'] and updated['sourceCredit']==body['sourceCredit'])
cleared=call('PATCH','/artworks/'+str(created['id']),'p',{**body,'sourceUrl':'','sourceCredit':'','expectedVersion':updated['version']})
check('提供者可以明确清空来源',cleared['sourceUrl']=='' and cleared['sourceCredit']=='')
api=session.get(base+'/v3/api-docs',timeout=15).json()
operations=sum(1 for entry in api['paths'].values() for method in entry if method in ['get','post','put','patch','delete','head','options'])
check('OpenAPI 覆盖 65 个接口（含策展助理）',operations==65)
(root/'docs/api-doc/openapi-current.json').write_text(json.dumps(api,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
report.update(finishedAt=datetime.datetime.now().isoformat(timespec='seconds'),passed=True,operations=operations,realArtworks=len(sources),exhibitions=len({r['exhibitionId'] for r in sources}))
(root/'docs/api-test/real-cases-api-results.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
print(json.dumps({'passed':True,'checks':len(report['checks']),'operations':operations}))
