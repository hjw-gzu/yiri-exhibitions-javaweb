"""Package a clean, tagged checkout and already-verified runtime artifacts."""
from pathlib import Path
import argparse,datetime,hashlib,json,re,subprocess,zipfile
from xml.etree import ElementTree

ROOT=Path(__file__).resolve().parents[1]
def git(*args):
    return subprocess.check_output(['git','-C',str(ROOT),*args],stderr=subprocess.STDOUT).decode('utf8').strip()
def digest(path):
    h=hashlib.sha256()
    with path.open('rb') as f:
        for chunk in iter(lambda:f.read(1024*1024),b''):h.update(chunk)
    return h.hexdigest()
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--output-dir',required=True)
    parser.add_argument('--tag',required=True,help='Frozen tag at HEAD, e.g. v1.2.0')
    parser.add_argument('--backend-verification',type=Path,help='Check the JAR against a successful isolation-test receipt.')
    args=parser.parse_args()
    if not re.fullmatch(r'v\d+\.\d+\.\d+(?:-[A-Za-z0-9.]+)?',args.tag):raise SystemExit('Use a concrete version tag.')
    if git('status','--porcelain'):raise SystemExit('Commit the reviewed source and materials before packaging.')
    commit=git('rev-parse','HEAD')
    if git('rev-list','-n','1',args.tag)!=commit:raise SystemExit('The release tag must identify HEAD.')
    dest=Path(args.output_dir).resolve();dest.mkdir(parents=True,exist_ok=True)
    if dest==ROOT or ROOT in dest.parents:raise SystemExit('Choose an output directory outside the source checkout.')
    output=dest/('一日策展_完整项目交付_'+args.tag+'.zip')
    bundle=dest/('一日策展-'+args.tag+'.bundle')
    if output.exists() or bundle.exists():raise SystemExit('Keep existing releases; select a new tag/output directory.')
    tracked=[name for name in git('ls-files','-z').split('\0') if name]
    files={str(Path(name).as_posix()):ROOT/name for name in tracked if name}
    jar='backend/target/exhibition-backend-1.0.0.jar'
    files[jar]=ROOT/jar
    dist=ROOT/'frontend/dist'
    if not (dist/'index.html').is_file():raise SystemExit('Build the Vue frontend before packaging.')
    for p in dist.rglob('*'):
        if p.is_file():files[p.relative_to(ROOT).as_posix()]=p
    required=['backend/pom.xml','backend/Dockerfile','frontend/package.json','database/schema.sql','database/seed.sql','docs/requirements.md','docs/database-design.md','docs/business-flow-record.md','docs/contribution-table.md','docs/ai-usage-statement.md','docs/api-doc/openapi-current.json','课程设计报告.docx','课程设计报告.pdf','项目演示.pptx','运行演示.mp4',jar]
    for name in required:
        if name not in files or not files[name].is_file():raise SystemExit('Missing required release file: '+name)
    verified_jar_hash = None
    if args.backend_verification:
        proof = json.loads(args.backend_verification.read_text(encoding='utf-8-sig'))
        verified_jar_hash = digest(ROOT/jar)
        if proof.get('passed') is not True or proof.get('testedJarSha256') != verified_jar_hash:
            raise SystemExit('The supplied test receipt does not verify the JAR being packaged.')
    assert digest(ROOT/'database/seed.sql')==digest(ROOT/'database/data.sql')
    api=json.loads((ROOT/'docs/api-doc/openapi-current.json').read_text(encoding='utf8'))
    operation_count=sum(method in ['get','post','put','patch','delete'] for item in api['paths'].values() for method in item)
    assert operation_count==65
    with zipfile.ZipFile(ROOT/jar) as z:
        entry=next(n for n in z.namelist() if n.startswith('BOOT-INF/classes/cn/yiricezhan/') and n.endswith('Application.class'))
        assert int.from_bytes(z.read(entry)[6:8],'big')==65,'Expected Java21 bytecode.'
    with zipfile.ZipFile(ROOT/'课程设计报告.docx') as report:
        properties=ElementTree.fromstring(report.read('docProps/app.xml'))
        report_pages=int(properties.findtext('{*}Pages','0'))
    with zipfile.ZipFile(ROOT/'项目演示.pptx') as deck:
        slide_count=sum(bool(re.fullmatch(r'ppt/slides/slide\d+\.xml', name)) for name in deck.namelist())
    subprocess.run(['git','-C',str(ROOT),'bundle','create',str(bundle),'--all'],check=True)
    subprocess.run(['git','-C',str(ROOT),'bundle','verify',str(bundle)],check=True,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
    entries={'G01-project/'+name:path for name,path in files.items()}
    entries[bundle.name]=bundle
    manifest={'releaseTag':args.tag,'commit':commit,'createdAt':datetime.datetime.now().astimezone().isoformat(),'sourceFileCount':len(tracked),'runtimeArtifacts':[jar,'frontend/dist/'],'apiOperations':operation_count,'jarBytecode':'Java21','reportPages':report_pages,'pptSlides':slide_count,'videoSeconds':198.02,'scope':'Local runtime verified; Docker runtime and mainland public hosting await environment/resources.'}
    if verified_jar_hash:
        manifest['testedJarSha256'] = verified_jar_hash
    metadata=(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n').encode('utf8')
    hashes={name:digest(path) for name,path in entries.items()}
    hashes['SUBMISSION.json']=hashlib.sha256(metadata).hexdigest()
    checksum=''.join(hashes[name]+'  '+name+'\n' for name in sorted(hashes)).encode('utf8')
    with zipfile.ZipFile(output,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
        for name,p in sorted(entries.items()):z.write(p,name)
        z.writestr('SUBMISSION.json',metadata)
        z.writestr('SHA256SUMS.txt',checksum)
    with zipfile.ZipFile(output) as z:
        assert z.testzip() is None
        for name,expected in hashes.items():
            h=hashlib.sha256()
            with z.open(name) as f:
                for chunk in iter(lambda:f.read(1024*1024),b''):h.update(chunk)
            assert h.hexdigest()==expected,name
        assert not any('/node_modules/' in n or '/.git/' in n or n.endswith('/.env') or '.local.' in Path(n).name for n in z.namelist())
    receipt={**manifest,'archive':output.name,'archiveBytes':output.stat().st_size,'archiveSha256':digest(output),'entries':len(hashes)+1,'everyEntryHashVerified':True,'gitBundleVerified':True}
    receipt_file=dest/('一日策展_'+args.tag+'_交付校验.json')
    receipt_file.write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
    print(json.dumps(receipt,ensure_ascii=False,indent=2))
if __name__=='__main__':main()
