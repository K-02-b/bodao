import { build } from 'esbuild';
import { readFileSync as read, writeFileSync as write, cpSync, readdirSync, mkdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
const dir = 'release/';
mkdirSync(dir, { recursive: true });
cpSync('public', dir, { recursive: true });
const src = read('index.html', 'utf8');
await build({
  external: ['./media/*'],
  entryPoints: ['src/main.tsx'],
  minify: true,
  legalComments: 'eof',
  bundle: true,
  format: 'iife',
  target: 'chrome99',
  outfile: dir + 'app.js',
  define: { 'process.env.NODE_ENV': '"production"' },
});
write(dir + 'index.html', src);
const files = [
  'index.html',
  'icon.svg',
  'icon-192.png',
  'icon-512.png',
  'app.css',
  'app.js',
  'manifest.webmanifest',
  'NOTICE.txt',
  ...readdirSync(dir + 'media').map((x) => 'media/' + x),
];
const rev = createHash('sha256');
for (const f of files) rev.update(read(dir + f));
const ver = rev.digest('hex').slice(0, 12);
write(
  dir + 'sw.js',
  `const V="bodao-${ver}",F=${JSON.stringify(files.map((n) => './' + n))};
self.addEventListener('install',e=>e.waitUntil((async()=>{const c=await caches.open(V);await c.addAll(F);await self.skipWaiting()})()));
self.addEventListener('activate',e=>e.waitUntil((async()=>{for(const k of await caches.keys())if(k.startsWith("bodao-")&&k!==V)await caches.delete(k);await self.clients.claim()})()));
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(u.origin!==location.origin||e.request.method!=='GET')return;
const file=u.pathname==='/'?'./index.html':'.'+u.pathname;
if(F.includes(file))e.respondWith(caches.open(V).then(c=>c.match(file)).then(hit=>hit||fetch(e.request)))})`,
);
const assets = {};
let css = read(dir + 'app.css', 'utf8');
const bin = (file) =>
  'data:image/' +
  (file.endsWith('svg') ? 'svg+xml' : 'jpeg') +
  ';base64,' +
  read(dir + file).toString('base64');
for (const name of readdirSync(dir + 'media')) {
  const url = bin('media/' + name);
  if (name.endsWith('.jpg')) assets[name.split('.')[0]] = url;
  else css = css.replaceAll('./media/' + name, url).replaceAll('/media/' + name, url);
}
write(
  dir + 'bodao-offline.html',
  src
    .replace('<html ', '<html data-portable ')
    .replace(/<link rel="icon".*$/m, '')
    .replace(
      '</body>',
      () =>
        '<template id="third-party-notices">' +
        read('public/NOTICE.txt', 'utf8').replaceAll('&', '&amp;').replaceAll('<', '&lt;') +
        '</template></body>',
    )
    .replace('<link rel="stylesheet" href="./app.css">', () => '<style>' + css + '</style>')
    .replace(
      '<script src="./app.js"></script>',
      () =>
        '<script>window.assets=' +
        JSON.stringify(assets) +
        ';' +
        read(dir + 'app.js', 'utf8').replace(/<\/script/gi, '<\\/script') +
        '</script>',
    ),
);
console.log('Bodao', ver, '·', files.length, 'assets');
