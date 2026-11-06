// Offline acceptance preview for the packaged Vue build. Requires Node.js, plus the running JAR.
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const { pipeline } = require('node:stream');
const root = path.resolve(__dirname, '../frontend/dist');
const api = new URL(process.env.API_TARGET || 'http://127.0.0.1:8080');
const port = Number(process.env.PREVIEW_PORT || 5173);
if (api.protocol !== 'http:' || !['localhost', '127.0.0.1', '[::1]'].includes(api.hostname))
  throw Error('API_TARGET must point to the local Java server.');
if (!fs.existsSync(path.join(root, 'index.html'))) throw Error('Build frontend or extract frontend/dist from the release.');
const types = {'.html':'text/html; charset=utf-8','.js':'text/javascript; charset=utf-8','.css':'text/css; charset=utf-8','.svg':'image/svg+xml','.png':'image/png','.jpg':'image/jpeg','.ico':'image/x-icon'};
http.createServer((req, res) => {
  let pathname;
  try { pathname = decodeURIComponent(new URL(req.url, 'http://localhost').pathname); }
  catch { res.writeHead(400).end(); return; }
  if (/^\/(api(?:\/|$)|doc\.html$|v3\/api-docs|webjars\/|swagger-ui)/.test(pathname)) {
    const upstream = http.request({hostname:api.hostname.replace(/^\[|\]$/g,''),port:api.port || 80,method:req.method,path:req.url,headers:req.headers}, reply => {
      res.writeHead(reply.statusCode, reply.headers);
      pipeline(reply, res, () => {});
    });
    upstream.setTimeout(30000, () => upstream.destroy(Error('Backend timeout')));
    upstream.on('error', () => { if (!res.headersSent) res.writeHead(502); res.end(); });
    req.on('aborted', () => upstream.destroy());
    req.pipe(upstream);
    return;
  }
  if (!['GET','HEAD'].includes(req.method)) { res.writeHead(405).end(); return; }
  if (/[\\:\0]/.test(pathname)) { res.writeHead(400).end(); return; }
  let file = path.resolve(root, '.' + pathname);
  if (file !== root && !file.startsWith(root + path.sep)) { res.writeHead(404).end(); return; }
  try { if (!fs.statSync(file).isFile()) file = path.join(root,'index.html'); }
  catch {
    if (path.extname(pathname) || pathname.startsWith('/assets/')) { res.writeHead(404).end(); return; }
    file = path.join(root,'index.html');
  }
  res.setHeader('Content-Type',types[path.extname(file)] || 'application/octet-stream');
  if (req.method === 'HEAD') { res.end(); return; }
  const stream = fs.createReadStream(file);
  stream.once('error', () => res.destroy());
  stream.pipe(res);
}).listen(port,'127.0.0.1',() => console.log('Preview: http://127.0.0.1:' + port));

