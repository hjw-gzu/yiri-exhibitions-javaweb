const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const path = require('node:path');
const { spawn } = require('node:child_process');
const { once } = require('node:events');

test('closing a page before its image arrives leaves the preview available', {timeout:10000}, async t => {
  let imageRequested;
  const started = new Promise(resolve => { imageRequested = resolve; });
  const backend = http.createServer((req, res) => {
    if (req.url === '/api/image') {
      imageRequested(res);
    } else {
      res.end('UP');
    }
  });
  backend.listen(0, '127.0.0.1');
  await once(backend, 'listening');
  t.after(() => { backend.closeAllConnections(); backend.close(); });
  const preview = spawn(process.execPath, [path.join(__dirname, 'preview-local.cjs')], {
    env:{...process.env, PREVIEW_PORT:'0', API_TARGET:'http://127.0.0.1:' + backend.address().port},
    stdio:['ignore','pipe','pipe'], windowsHide:true,
  });
  t.after(() => preview.kill());
  const [message] = await once(preview.stdout, 'data');
  const base = message.toString().trim().replace('Preview: ', '');
  const request = http.get(base + '/api/image');
  request.on('error', () => {});
  const outstanding = await started;
  const closed = new Promise(resolve => request.once('close', resolve));
  request.destroy();
  await closed;
  outstanding.end('late image');
  const response = await fetch(base + '/api/health');
  assert.equal(await response.text(), 'UP');
});

