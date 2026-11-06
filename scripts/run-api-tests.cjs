// Only run against a disposable local database initialized with database/seed.sql.
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { createRequire } = require('node:module');

const project = path.resolve(__dirname, '..');
const output = path.join(project, 'docs', 'api-test');
const baseUrl = process.env.API_BASE_URL || 'http://127.0.0.1:8080';
const parsed = new URL(baseUrl);
if (!['127.0.0.1', 'localhost', '[::1]'].includes(parsed.hostname)) {
  throw new Error('This fixture-changing test runner is limited to localhost.');
}
const secret = process.env.JWT_SECRET;
if (!secret || Buffer.byteLength(secret, 'utf8') < 32) {
  throw new Error('Set JWT_SECRET to the same development secret as the local backend.');
}
const demoPassword = process.env.DEMO_PASSWORD;
if (!demoPassword) throw new Error('Set DEMO_PASSWORD for the dedicated seed accounts.');
// Install Newman outside the project or in a dedicated tooling directory.
const toolRequire = process.env.NEWMAN_MODULE_DIR
  ? createRequire(path.join(path.resolve(process.env.NEWMAN_MODULE_DIR), 'package.json'))
  : require;
const newman = toolRequire('newman');
const fixtureIds = JSON.parse(fs.readFileSync(path.join(output, 'week1-fixture-ids.json'), 'utf8'));
const now = Math.floor(Date.now() / 1000);
function signed(claims) {
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const payload = Buffer.from(JSON.stringify(claims)).toString('base64url');
  const input = `${header}.${payload}`;
  return `${input}.${crypto.createHmac('sha256', secret).update(input).digest('base64url')}`;
}
const claims = { iss: 'yiricezhan', sub: '1', iat: now - 10, exp: now + 300 };
const pieces = signed(claims).split('.');
pieces[2] = (pieces[2][0] === 'a' ? 'b' : 'a') + pieces[2].slice(1);
const { exp, ...noExp } = claims;
const username = `w1_${Date.now().toString(36)}_${crypto.randomBytes(2).toString('hex')}`;
const variables = {
  ...fixtureIds, base_url: baseUrl, demo_password: demoPassword,
  new_username: username, upper_username: username.toUpperCase(),
  invalid_token: 'not-a-jwt', tampered_token: pieces.join('.'),
  expired_token: signed({ ...claims, iat: now - 300, exp: now - 60 }),
  no_exp_token: signed(noExp), wrong_issuer_token: signed({ ...claims, iss: 'another-service' }),
  forged_role_token: signed({ ...claims, role: 'ADMIN' }),
};
const environment = {
  name: 'local in-memory verification',
  values: Object.entries(variables).map(([key, value]) => ({ key, value: String(value), enabled: true })),
};
newman.run({
  collection: path.join(output, 'week1.postman_collection.json'), environment,
  reporters: [], timeoutRequest: 10000, timeoutScript: 5000,
}, (error, summary) => {
  if (error) { console.error(error.message); process.exitCode = 1; return; }
  const result = {
    executedAt: new Date().toISOString(), runner: 'Newman 6.2.3 / Postman Collection v2.1',
    baseUrl, fixtureIds, stats: summary.run.stats,
    failures: summary.run.failures.map(f => ({ request: f.source?.name, test: f.error?.test, message: f.error?.message })),
    requests: summary.run.executions.map(x => ({
      name: x.item.name, method: x.request.method, path: x.request.url.getPathWithQuery(),
      http: x.response?.code,
      assertions: (x.assertions || []).map(a => ({ name: a.assertion, passed: !a.error, message: a.error?.message })),
    })),
  };
  // Never export request headers, environment values, response bodies or credentials.
  const destination = process.env.API_TEST_RESULT || path.join(output, 'week1-newman-latest.json');
  fs.writeFileSync(destination, JSON.stringify(result, null, 2) + '\n');
  console.log(JSON.stringify({ requests: result.stats.requests, assertions: result.stats.assertions, failures: result.failures }, null, 2));
  process.exitCode = result.failures.length ? 1 : 0;
});
