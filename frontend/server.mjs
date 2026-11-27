import http from 'node:http';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';

const port = Number(process.env.FRONTEND_PORT || 4173);
const endpoint = process.env.GRAPHQL_ENDPOINT || 'http://localhost:28080/graphql';
const assets = new Map([
  ['/', ['index.html', 'text/html; charset=utf-8']],
  ['/index.html', ['index.html', 'text/html; charset=utf-8']],
  ['/styles.css', ['styles.css', 'text/css; charset=utf-8']],
  ['/app.js', ['app.js', 'text/javascript; charset=utf-8']],
  ['/lib.js', ['lib.js', 'text/javascript; charset=utf-8']]
]);

function json(res, status, value) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(value));
}

const server = http.createServer(async (req, res) => {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Referrer-Policy', 'no-referrer');
  const pathname = new URL(req.url, 'http://127.0.0.1').pathname;
  if (pathname === '/graphql') {
    if (req.method !== 'POST') {
      res.setHeader('Allow', 'POST');
      return json(res, 405, { errors: [{ message: 'Utilice POST para enviar una operación GraphQL.' }] });
    }
    if (!req.headers['content-type']?.toLowerCase().startsWith('application/json')) return json(res, 415, { errors: [{ message: 'Utilice Content-Type application/json.' }] });
    if (req.headers.origin) {
      const allowed = [`http://localhost:${port}`, `http://127.0.0.1:${port}`];
      if (!allowed.includes(req.headers.origin)) return json(res, 403, { errors: [{ message: 'Origen no permitido.' }] });
    }
    try {
      const chunks = [];
      let size = 0;
      for await (const chunk of req) {
        size += chunk.length;
        if (size > 65536) return json(res, 413, { errors: [{ message: 'La solicitud supera el tamaño permitido.' }] });
        chunks.push(chunk);
      }
      let payload;
      try { payload = JSON.parse(Buffer.concat(chunks).toString('utf8')); }
      catch { return json(res, 400, { errors: [{ message: 'La solicitud debe contener JSON válido.' }] }); }
      if (typeof payload.query !== 'string') return json(res, 400, { errors: [{ message: 'Falta la operación GraphQL.' }] });
      const upstream = await fetch(endpoint, {
        method: 'POST', headers: { 'Content-Type': 'application/json', 'Accept': 'application/graphql-response+json, application/json' },
        body: JSON.stringify(payload), signal: AbortSignal.timeout(15000)
      });
      const body = await upstream.text();
      try { JSON.parse(body); }
      catch { return json(res, 502, { errors: [{ message: 'El servicio devolvió una respuesta no válida. Compruebe el inventario antes de repetir un registro.' }] }); }
      res.writeHead(upstream.status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
      return res.end(body);
    } catch {
      return json(res, 502, { errors: [{ message: 'No se pudo confirmar la respuesta del servicio. Si estaba registrando, consulte el inventario antes de repetir la operación.' }] });
    }
  }
  if (!['GET', 'HEAD'].includes(req.method)) return json(res, 405, { errors: [{ message: 'Método no permitido.' }] });
  const asset = assets.get(pathname);
  if (!asset) {
    if (pathname === '/favicon.ico') { res.writeHead(204); return res.end(); }
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }); return res.end('Página no encontrada.');
  }
  try {
    const body = await readFile(fileURLToPath(new URL('./public/' + asset[0], import.meta.url)));
    res.writeHead(200, { 'Content-Type': asset[1], 'Cache-Control': 'no-cache' });
    res.end(req.method === 'HEAD' ? undefined : body);
  } catch {
    res.writeHead(500); res.end('No se pudo cargar la interfaz.');
  }
});
server.requestTimeout = 20000;
server.listen(port, '127.0.0.1', () => console.log(`Frontend: http://localhost:${port}
Proxy GraphQL: ${endpoint}
Ctrl+C para detener únicamente el frontend.`));
server.on('error', error => { console.error(error.code === 'EADDRINUSE' ? `El puerto ${port} está ocupado. Configure FRONTEND_PORT con otro puerto libre.` : 'No se pudo iniciar el servidor local.'); process.exitCode = 1; });
