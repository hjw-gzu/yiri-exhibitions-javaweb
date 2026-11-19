"""Local-only verification with a disposable, database-scoped test account."""
from pathlib import Path
import base64, datetime, hashlib, json, os, re, secrets, shutil, socket, subprocess, sys, time
from urllib.request import build_opener, ProxyHandler
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
WORK = Path(os.environ['YIRI_VERIFY_WORK']).resolve()
WORK.mkdir(parents=True, exist_ok=True)
CLIENT = os.environ['MYSQL_CLIENT']
OPTIONS = os.environ['MYSQL_TEST_OPTIONS']
JAVA_HOME = Path(os.environ['JAVA_HOME'])
JAVA = JAVA_HOME / ('bin/java.exe' if os.name == 'nt' else 'bin/java')
MAVEN = os.environ['MAVEN_COMMAND']
MAVEN_REPO = os.environ['MAVEN_REPO']
MYSQL_PORT = int(os.environ.get('MYSQL_TEST_PORT', '33307'))
TEMP = os.environ['TEMP']
PORT = int(os.environ.get('YIRI_VERIFY_API_PORT', '18107'))
NOW = datetime.datetime.now().astimezone()
STAMP = NOW.strftime('%Y%m%d_%H%M%S')
CORE = 'yiri_w3_' + STAMP
INTEGRATION = 'yiri_assistant_it_' + STAMP
USER = 'yqa_' + secrets.token_hex(5)
PASSWORD = secrets.token_urlsafe(32)
FLAGS = subprocess.CREATE_NO_WINDOW if os.name == 'nt' else 0
MYSQL = [CLIENT, '--defaults-extra-file=' + OPTIONS, '--protocol=tcp', '--host=127.0.0.1', '--port=' + str(MYSQL_PORT), '--default-character-set=utf8mb4', '--batch', '--skip-column-names']
REPORT = {'date': NOW.isoformat(), 'scope': 'Disposable databases/account; no existing credentials decrypted; no live demo mutations; no paid model calls', 'databases': [CORE, INTEGRATION], 'stages': []}
http = build_opener(ProxyHandler({}))

def sql(statement, database=None):
    command = MYSQL + (['--database=' + database] if database else [])
    result = subprocess.run(command, input=statement.encode(), stdout=subprocess.PIPE, stderr=subprocess.PIPE, creationflags=FLAGS)
    if result.returncode:
        # SQL may contain generated passwords, so never echo it or raw client output.
        raise RuntimeError('A local database preparation/check failed (details not printed).')
    return result.stdout.decode('utf8').strip()

def phase(name):
    REPORT['stages'].append(name)
    print(name, flush=True)

def execute(command, cwd, env, log):
    with log.open('wb') as output:
        result = subprocess.run(command, cwd=cwd, env=env, stdout=output, stderr=subprocess.STDOUT, creationflags=FLAGS)
    if result.returncode:
        raise RuntimeError(log.name + ' failed; inspect the local verification log.')

def url(database):
    return 'jdbc:mysql://127.0.0.1:' + str(MYSQL_PORT) + '/' + database + '?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'

env = os.environ.copy()
env.update(TEMP=TEMP, TMP=TEMP, PYTHONDONTWRITEBYTECODE='1', DB_USERNAME=USER, DB_PASSWORD=PASSWORD,
           JWT_SECRET=base64.b64encode(secrets.token_bytes(48)).decode(), SPRING_PROFILES_ACTIVE='dev', API_DOCS_ENABLED='true',
           DEEPSEEK_API_KEY='', SERVER_ADDRESS='127.0.0.1', SERVER_PORT=str(PORT), JAVA_HOME=str(JAVA_HOME),
           MAVEN_SKIP_RC='1', MAVEN_OPTS=(env.get('MAVEN_OPTS', '') + ' "-Djava.io.tmpdir=' + TEMP + '"').strip())
process = None
created_user = False
try:
    with socket.socket() as port:
        if port.connect_ex(('127.0.0.1', PORT)) == 0:
            raise RuntimeError('The dedicated verification port is already occupied.')
    for db in [CORE, INTEGRATION]:
        assert re.fullmatch(r'yiri_(?:w3|assistant_it)_\d{8}_\d{6}', db)
        sql('CREATE DATABASE `' + db + '` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;')
        for filename in ['schema.sql', 'seed.sql']:
            sql((ROOT / 'database' / filename).read_text(encoding='utf-8-sig'), db)
    sql("CREATE USER '" + USER + "'@'127.0.0.1' IDENTIFIED BY '" + PASSWORD + "';")
    created_user = True
    for db in [CORE, INTEGRATION]:
        sql("GRANT SELECT,INSERT,UPDATE,DELETE,ALTER ON `" + db + "`.* TO '" + USER + "'@'127.0.0.1';")
    phase('Prepared two seeded databases and a database-scoped disposable account.')
    seed_counts = {}
    for row in sql((ROOT / 'database/verify-seed.sql').read_text(encoding='utf-8-sig'), CORE).splitlines():
        name, value = row.rsplit('\t', 1)
        seed_counts[name] = int(value)
    assert all(value == 0 for value in seed_counts.values()), 'Seed validation failed.'
    REPORT['seedChecks'] = seed_counts
    stage = WORK / 'harness'
    for folder in ['scripts', 'docs/api-test', 'backend/storage/demo']:
        (stage / folder).mkdir(parents=True, exist_ok=True)
    for file in ['check-week2.py', 'check-week2-transactions.py']:
        shutil.copy2(ROOT / 'scripts' / file, stage / 'scripts' / file)
    shutil.copy2(next((ROOT / 'backend/storage/demo').glob('*.png')), stage / 'backend/storage/demo/fixture.png')
    storage = WORK / ('storage-' + STAMP)
    shutil.copytree(ROOT / 'backend/storage/demo', storage / 'demo')
    env.update(DB_URL=url(CORE), FILE_STORAGE_ROOT=str(storage), API_BASE_URL='http://127.0.0.1:' + str(PORT),
               DEMO_PASSWORD='Cezhan2026!', TEST_DB=CORE, MYSQL_CLIENT=CLIENT, MYSQL_TEST_OPTIONS=OPTIONS)
    test_env = env.copy()
    test_env.update(DB_URL=url(INTEGRATION), ASSISTANT_INTEGRATION_TEST='true', MAVEN_BASEDIR=str(ROOT / 'backend'))
    execute([MAVEN, '-B', '-o', '-s', '../scripts/maven-settings.xml', '-Dmaven.repo.local=' + MAVEN_REPO, 'package'], ROOT / 'backend', test_env, WORK / 'maven-integration.log')
    suites = []
    for file in sorted((ROOT / 'backend/target/surefire-reports').glob('TEST-*.xml')):
        suite = ET.parse(file).getroot()
        suites.append({key: suite.attrib[key] for key in ['name', 'tests', 'failures', 'errors', 'skipped']})
    counts = {key: sum(int(suite[key]) for suite in suites) for key in ['tests', 'failures', 'errors', 'skipped']}
    assert counts['failures'] == counts['errors'] == counts['skipped'] == 0
    assert counts['tests'] >= 46
    REPORT['javaTests'] = {'totals': counts, 'suites': suites, 'model': 'controlled test double; no paid calls'}
    jar = ROOT / 'backend/target/exhibition-backend-1.0.0.jar'
    jar_hash = hashlib.sha256()
    with jar.open('rb') as built:
        for chunk in iter(lambda: built.read(1024 * 1024), b''):
            jar_hash.update(chunk)
    REPORT['testedJarSha256'] = jar_hash.hexdigest()
    phase('Maven packaged the application and passed ' + str(counts['tests']) + ' Java tests.')
    with (WORK / 'backend.log').open('wb') as output:
        process = subprocess.Popen([str(JAVA), '-Djava.io.tmpdir=' + TEMP, '-Duser.timezone=Asia/Shanghai', '-jar', str(jar)], cwd=WORK, env=env, stdout=output, stderr=subprocess.STDOUT, creationflags=FLAGS)
        ready = False
        for attempt in range(100):
            if process.poll() is not None:
                raise RuntimeError('The isolated application exited; inspect backend.log.')
            try:
                with http.open(env['API_BASE_URL'] + '/api/health', timeout=2) as response:
                    ready = response.status == 200 and json.load(response)['data']['status'] == 'UP'
            except Exception:
                pass
            if ready:
                break
            time.sleep(.5)
        assert ready, 'Isolated application health timeout.'
        phase('Isolated Java 21 application is healthy; existing preview is untouched.')
        execute([sys.executable, str(stage / 'scripts/check-week2.py')], stage, env, WORK / 'core-flow.log')
        flow = json.loads((stage / 'docs/api-test/week2-http-results.json').read_text(encoding='utf8'))
        assert flow['pass'] == len(flow['cases'])
        REPORT['businessFlow'] = flow
        phase('Business main flow, exception flow and ownership checks passed: ' + str(flow['pass']))
        execute([sys.executable, str(stage / 'scripts/check-week2-transactions.py')], stage, env, WORK / 'transactions.log')
        transactions = json.loads((stage / 'docs/api-test/week2-transaction-results.json').read_text(encoding='utf8'))
        assert all(item['passed'] for item in transactions['checks'])
        REPORT['transactions'] = transactions
        phase('Database failure injection and concurrent races passed: ' + str(len(transactions['checks'])))
    process.terminate()
    process.wait(timeout=15)
    process = None
    REPORT['passed'] = True
except Exception as failure:
    REPORT['passed'] = False
    REPORT['failure'] = str(failure)
    raise
finally:
    if process and process.poll() is None:
        process.terminate()
        try:
            process.wait(timeout=15)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait()
    if created_user:
        sql("DROP USER '" + USER + "'@'127.0.0.1';")
        REPORT['disposableAccountRemoved'] = True
    REPORT['finishedAt'] = datetime.datetime.now().astimezone().isoformat()
    (WORK / 'verification-results.json').write_text(json.dumps(REPORT, ensure_ascii=False, indent=2) + '\n', encoding='utf8')
    print(json.dumps({'passed': REPORT.get('passed', False), 'stages': len(REPORT['stages']), 'accountRemoved': REPORT.get('disposableAccountRemoved', False)}), flush=True)
