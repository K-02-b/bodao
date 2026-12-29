import { chromium } from 'playwright-core';
import assert from 'node:assert/strict';
import { readFileSync, mkdirSync } from 'node:fs';

const url = process.env.BODAO_URL || 'http://127.0.0.1:3000/';
const out = 'build/screens';
mkdirSync(out, { recursive: true });
const browser = await chromium.launch({
  executablePath: process.env.CHROMIUM || '/usr/bin/chromium',
  args: ['--disable-dev-shm-usage'],
});
const failures = [];
const err = [];
let serial = 0;
let p;
const btn = (name, ctx = p) => ctx.getByRole('button', { name, exact: typeof name === 'string' });
const hit = async (name, ctx = p) => btn(name, ctx).first().click();
const deferred = async () =>
  p.evaluate(() => new Promise((ok) => requestAnimationFrame(() => requestAnimationFrame(() => ok(true)))));
const shot = async (name) => {
  await deferred();
  await p.screenshot({ path: out + '/' + name + '.png', animations: 'disabled' });
};
const read = async (sel) => (await p.locator(sel).first().innerText()).trim();
async function page(w = 390, h = 844, serviceWorkers = 'block') {
  p = await browser.newPage({
    viewport: { width: w, height: h },
    deviceScaleFactor: 1,
    locale: 'zh-CN',
    serviceWorkers,
    acceptDownloads: true,
  });
  p.setDefaultTimeout(5500);
  p.on('pageerror', (e) => err.push(String(e)));
  p.on('dialog', (d) => d.dismiss());
  return p;
}
async function open(route = url) {
  await p.goto(route);
  await p.locator('.device').first().waitFor();
  await deferred();
}
async function check(name, fn) {
  try {
    const old = err.length;
    await fn();
    assert.deepEqual(err.slice(old), []);
    console.log('PASS', name);
  } catch (e) {
    failures.push(name);
    console.error('FAIL', name, e.stack?.split('\n').slice(0, 11).join('\n'));
    await p?.screenshot({ path: out + '/failure-' + serial + '.png' }).catch(() => {});
  } finally {
    serial++;
    await p?.close();
  }
}
async function toggle(label, value) {
  const sw = p.getByRole('switch', { name: label, exact: true });
  if ((await sw.getAttribute('aria-checked')) !== String(value)) await sw.click();
  assert.equal(await sw.getAttribute('aria-checked'), String(value));
}
async function overflow() {
  const sizes = await p.evaluate(() => [
    document.documentElement.scrollWidth,
    innerWidth,
    ...Array.from(
      document.querySelectorAll('.screen,.pane,.scroll,.sheetInner'),
      (e) => e.scrollWidth - e.clientWidth,
    ),
  ]);
  assert.ok(sizes[0] <= sizes[1] + 1 && Math.max(...sizes.slice(2)) <= 2, JSON.stringify(sizes));
}
const showReminder = async () => {
  await hit('我的');
  await hit(/^消息提醒/);
};
async function reminderFlow() {
  await toggle('自动检查新消息', true);
  await hit(/^检查间隔/);
  const input = p.getByLabel(/自定义间隔/);
  await input.fill('0');
  assert.ok(await btn('保存间隔').isDisabled());
  await input.fill('1441');
  assert.ok(await btn('保存间隔').isDisabled());
  await input.fill('7');
  assert.match(await read('.sheetInner'), /后台至少间隔 15 分钟/);
  await shot('interval');
  await hit('保存间隔');
  await toggle('检查全部订阅', false);
  await hit(/^单独提醒名单/);
  const row = p.getByRole('checkbox').filter({ hasText: '橘猫' }).first();
  assert.equal(await row.getAttribute('aria-checked'), 'false');
  await row.click();
  assert.equal(await row.getAttribute('aria-checked'), 'true');
  await hit('完成');
  await toggle('检查全部订阅', true);
  await toggle('检查全部订阅', false);
  assert.match(await read('.settings'), /单独提醒名单[\s\S]*2 串/);
  await hit(/^提醒条件/);
  const values = p.locator('.numeric input');
  await values.nth(0).fill('0');
  assert.ok(await btn('保存条件').isDisabled());
  await values.nth(1).fill('2');
  await values.nth(2).fill('150');
  await hit('保存条件');
  await p.waitForTimeout(280);
  await p.reload();
  await showReminder();
  assert.equal(await p.getByRole('switch', { name: '检查全部订阅' }).getAttribute('aria-checked'), 'false');
  assert.match(await read('.settings'), /前台 7 分钟 · Android 后台至少 15 分钟/);
  assert.match(await read('.settings'), /PO 2 楼 或 新增 150 字/);
  await hit(/^单独提醒名单/);
  assert.equal(await row.getAttribute('aria-checked'), 'true');
  assert.doesNotMatch(await row.innerText(), /已订阅/);
  await hit('完成');
}
const api = { id: 71231001, second: 71232001, number: 23 };
const item = (id, n = 23) => ({
  no: id,
  title: '本机测试串 ' + id,
  body: '测试页面。网络和本机保持同一进度。',
  time: '02-03',
  po: true,
  author: 'TestPO',
  replies: n,
});
function thread(id, n, page) {
  const replies = [];
  for (let i = 1 + (page - 1) * 19; i <= Math.min(page * 19, n); i++) {
    replies.push({
      no: id + 3 * i,
      author: i % 3 === 0 ? 'TestPO' : 'Tester',
      time: '10:00',
      body: '第 ' + (i + 1) + ' 楼的内容，归档可以保留这一句。' + (i === 21 ? '海鸥' : '🌊'),
      po: i % 3 === 0,
    });
  }
  return { op: item(id, n), replies, page, pages: Math.max(1, Math.ceil(n / 19)), total: n + 1 };
}
async function fakeSite() {
  const queries = [];
  await p.route('**/read/**', async (route) => {
    const u = new URL(route.request().url());
    queries.push(u.href);
    assert.equal(route.request().headers()['cookie'], undefined);
    const json =
      u.pathname === '/read/board'
        ? { items: [item(api.id, api.number), item(api.second, 1)] }
        : thread(
            +u.searchParams.get('no'),
            +u.searchParams.get('no') === api.id ? api.number : 1,
            +u.searchParams.get('page'),
          );
    await route.fulfill({ json });
  });
  return queries;
}
const liveBoard = async () => {
  await hit('体验区');
  await hit(/^X 岛在线/);
  await p.locator('.cell').first().waitFor();
};
const clickOpenFirst = () => p.locator('.cell .bodyTap').first().click();
const pos = () => read('.pageNum b');
try {
  await check('phone widths and desktop shared state', async () => {
    await page();
    await open();
    await shot('home');
    for (const [width, height] of [
      [320, 640],
      [360, 800],
      [390, 844],
      [430, 932],
      [768, 1024],
      [1280, 760],
      [1440, 950],
    ]) {
      await p.setViewportSize({ width, height });
      await deferred();
      await p.waitForFunction(
        (count) => document.querySelectorAll('.device').length === count,
        width >= 1080 ? 3 : width >= 720 ? 2 : 1,
      );
      await overflow();
    }
    await shot('desktop');
    const three = p.locator('.device');
    const count = await three.nth(2).locator('.entry').count();
    await three.first().locator('.cell').first().getByTitle('保存到本机').click();
    assert.equal(await three.nth(2).locator('.entry').count(), count + 1);
    await hit('模拟断网');
    assert.match(await three.nth(1).innerText(), /本机副本/);
    await hit('恢复联网');
    await hit('深色');
    assert.equal(await p.getAttribute('html', 'data-theme'), 'dark');
    await hit('获取应用');
    const links = p.locator('.downloads a');
    assert.deepEqual(
      await links.evaluateAll((nodes) =>
        nodes.map((a) => [a.getAttribute('href'), a.hasAttribute('download')]),
      ),
      [
        ['./Bodao-Android.apk', true],
        ['./bodao-source.zip', true],
        ['./bodao-offline.html', true],
        ['./design.html', false],
        ['https://github.com/K-02-b/bodao', false],
      ],
    );
    assert.equal(await links.last().getAttribute('rel'), 'noopener noreferrer');
    await overflow();
  });
  await check('reading, named bookmarks, precise offline transition and completion', async () => {
    await page();
    await open();
    await hit(/^继续阅读/);
    assert.equal(await pos(), '186');
    await shot('reader');
    await p.locator('.quoteLink').first().click();
    assert.match(await read('.sheetInner'), /186 楼/);
    await hit('关闭');
    await hit(/只看 PO/);
    assert.equal(await p.locator('article.post:not(:has(.postMeta i))').count(), 0);
    await hit(/只看 PO/);
    await hit('跳转楼层');
    await p.getByPlaceholder(/输入楼层/).fill('188');
    await hit('跳转');
    await deferred();
    assert.equal(await pos(), '188');
    await p.locator('article.post').filter({ hasText: '188 楼' }).first().getByLabel('添加书签').click();
    await p.getByPlaceholder('给这一楼起个名字').fill('约定好再来');
    await hit('保存书签');
    await p.locator('.posts').evaluate((el) => {
      el.scrollTop += 34;
    });
    await deferred();
    const first = await p.locator('.posts').evaluate((el) => el.scrollTop);
    await p.locator('.readerFilters button').first().click();
    await p.getByRole('switch', { name: '模拟断网' }).click();
    assert.match(await read('.readerFilters'), /本机副本/);
    assert.equal(await pos(), '188');
    assert.ok(Math.abs((await p.locator('.posts').evaluate((el) => el.scrollTop)) - first) <= 2);
    await p.locator('.readerFilters button').first().click();
    await hit(/^在线阅读/);
    assert.equal(await pos(), '188');
    await hit('管理归档');
    await hit(/^补齐最新楼层/);
    await hit('返回');
    await hit('归档', p.locator('nav'));
    await hit('书签');
    await hit(/^约定好再来/);
    assert.equal(await pos(), '188');
    await hit('串内搜索');
    await p.getByPlaceholder('关键词、串号或楼号').fill('金色');
    await p.locator('.result').first().click();
    assert.equal(await pos(), '186');
    await hit('跳转楼层');
    await hit('最新一楼');
    await deferred();
    assert.equal(await pos(), '218');
    await p.waitForTimeout(300);
    await p.reload();
    await hit(/^继续阅读/);
    assert.equal(await pos(), '218');
  });
  await check('thumb navigation, exact page round trip and reference back stack', async () => {
    await page(360, 760);
    await open();
    await hit('选版 ▾');
    await shot('boards');
    await hit('宠物', p.locator('.sheetInner .block').last());
    assert.equal(await read('.boardScroll button[aria-pressed=true]'), '宠物');
    await p.locator('.cell .quickReply').first().click();
    await p.locator('textarea').fill('草稿，不发布');
    await p.goBack();
    await p.locator('.cell').first().waitFor();
    await hit('时间线');
    await hit(/^继续阅读/);
    await deferred();
    const top = () => p.locator('.posts').evaluate((el) => el.scrollTop);
    await p.locator('.posts').evaluate((el) => (el.scrollTop += 34));
    await deferred();
    const before = await top();
    assert.equal(await read('.pageJump'), '13/15 页');
    await hit('下一页', p.locator('.readerFoot'));
    assert.equal(await pos(), '196');
    await hit('上一页', p.locator('.readerFoot'));
    assert.equal(await pos(), '186');
    assert.ok(Math.abs((await top()) - before) <= 2);
    await p.locator('.quoteLink').first().click();
    await shot('reference');
    await hit('定位到这一楼');
    await btn(/回到 186 楼/).waitFor();
    await p.goBack();
    await btn(/回到 186 楼/).waitFor({state:'hidden'});
    assert.ok(Math.abs((await top()) - before) <= 2);
    await hit('跳转页码');
    await p.getByPlaceholder(/输入页码/).fill('2');
    await shot('jump');
    await hit('跳转');
    assert.equal(await pos(), '16');
    await p.setViewportSize({width:320,height:640});
    await overflow();
    const sizes = await p.locator('.readerFoot button').evaluateAll((buttons) => buttons.map((b) => [b.offsetWidth,b.offsetHeight]));
    assert.ok(sizes.every(([w,h]) => w >= 44 && h >= 44),JSON.stringify(sizes));
  });
  await check('full vs dedicated reminder list and local cookie boundaries', async () => {
    await page();
    await open();
    await showReminder();
    await reminderFlow();
    await hit('返回');
    await hit(/^饼干管理/);
    await shot('cookies');
    for (const label of [/^登录获取饼干/, /^手动导入/, /^从二维码图片导入/]) {
      await hit(label);
      assert.equal(await p.locator('input').count(), 0);
      assert.match(await read('.sheetInner'), /网页预览不接收/);
      await hit('关闭');
    }
    await hit('返回');
    await hit(/^消息中心/);
    await hit('全部已读');
    assert.doesNotMatch(await read('.pane'), /条未读/);
  });
  await check('draft recovery, local posting and reply', async () => {
    await page();
    await open();
    await hit('发串');
    await p.locator('textarea').fill('今晚想去灯塔听浪。');
    await p.getByPlaceholder('标题（可选）').fill('测试发串');
    await hit('返回');
    await hit('我的');
    await hit(/^草稿箱/);
    await hit(/^体验区新串/);
    assert.equal(await p.locator('textarea').inputValue(), '今晚想去灯塔听浪。');
    await hit('试发');
    assert.match(await read('.cell'), /测试发串/);
    await clickOpenFirst();
    await hit('引用回复');
    await p.locator('textarea').fill('一起走！');
    await hit('试发');
    await p.getByText('一起走！', { exact: true }).first().waitFor();
    assert.equal(await p.locator('article.post').count(), 2);
  });
  await check('JSON export, local import, search and re-open', async () => {
    await page();
    await open();
    await hit(/^继续阅读/);
    await hit('串菜单');
    await hit(/^导出文字/);
    const wait = p.waitForEvent('download');
    await hit(/^JSON/);
    const download = await wait;
    const json = JSON.parse(readFileSync(await download.path(), 'utf8'));
    assert.equal(json.posts.length, 218);
    assert.equal(json.thread.threadId, json.posts[0].id);
    assert.ok(!JSON.stringify(json).includes('userhash='));
    await hit('返回');
    await hit('归档', p.locator('nav'));
    await hit('导入归档');
    const sample = {
      thread: { threadId: 7331133, board: '测试版', title: '从电脑导入的串' },
      posts: [
        {
          id: 7331133,
          threadId: 7331133,
          cookie: 'TestPO',
          content: '山野荞麦面<script>anything</script>',
          isPo: true,
        },
        { id: 7331135, threadId: 7331133, cookie: 'TestB', content: '面馆在路口。' },
      ],
    };
    await p.locator('input[type=file]').setInputFiles({
      name: 'test.json',
      mimeType: 'application/json',
      buffer: Buffer.from(JSON.stringify(sample)),
    });
    await p.getByText('从电脑导入的串', { exact: true }).first().waitFor();
    await hit('搜索本机');
    await p.locator('.searchBar input').fill('山野荞麦面');
    assert.equal(await p.locator('.result').count(), 1);
    await p.locator('.result').first().click();
    assert.equal(await p.locator('.post').count(), 2);
    assert.equal(await p.locator('.post script').count(), 0);
  });
  await check('board position, reader/exporter formats and resuming a local copy online', async () => {
    await page(360, 770);
    await fakeSite();
    await open();
    const home = p.locator('.home .scroll');
    await home.evaluate((el) => (el.scrollTop = 520));
    await deferred();
    const offset = await home.evaluate((el) => el.scrollTop);
    assert.ok(offset > 100);
    await p.locator('.home .cell .bodyTap').nth(3).click();
    await hit('返回');
    assert.ok(Math.abs((await home.evaluate((el) => el.scrollTop)) - offset) <= 2);
    await hit('归档', p.locator('nav'));
    async function file(name, content) {
      await hit('导入归档');
      await p
        .locator('input[type=file]')
        .setInputFiles({ name, mimeType: 'application/json', buffer: Buffer.from(JSON.stringify(content)) });
      await p.locator('.sheet').waitFor({ state: 'hidden' });
    }
    const one = {
      id: String(api.id),
      timestamp: '2026-02-01 12:44',
      cookie: 'TestPO',
      title: '导入后接回原串',
      content: '测试页面。网络和本机保持同一进度。',
      is_po: true,
    };
    await file('from-exporter.json', {
      1: [{ ...one, id: String(api.id + 3), content: '旧的第二楼', is_po: false }],
      0: [one],
    });
    const entry = p.locator('.entryMain').filter({ hasText: '导入后接回原串' });
    await entry.click();
    assert.equal(await p.locator('.postMeta i').count(), 1);
    assert.match(await read('.postMeta'), /2026-02-01/);
    await hit('跳转楼层');
    await hit('最新一楼');
    assert.equal(await pos(), '2');
    await p.locator('.readerFilters button').first().click();
    await hit(/^接回 X 岛原串/);
    await hit('核对并续读');
    await p.getByText('X 岛在线', { exact: true }).waitFor();
    assert.equal(await pos(), '2');
    assert.match(await read('.pageNum'), /24/);
    await hit('返回');
    await hit('返回');
    assert.equal(await entry.count(), 1);
    await file('flat.json', [{ ...one, id: '7000555', title: '来自扁平数组', timestamp: '2026-02-11 10:00' }]);
    await p.locator('.entryMain').filter({ hasText: '来自扁平数组' }).click();
    assert.match(await read('.postMeta'), /2026-02-11/);
    await hit('返回');
    await file('reader.json', {
      thread: { threadId: 7011100, title: '带标签的日记', tags: [{ tagName: '散步' }] },
      posts: [{ id: 7011100, createdAt: 1717068423, isPo: true, content: '第一行<br>第二行' }],
    });
    await hit('标签');
    await hit(/# 散步/);
    await p.locator('.entryMain').filter({ hasText: '带标签的日记' }).click();
    assert.match(await read('.postMeta'), /2024/);
    assert.match(await read('.post .text'), /第一行\s+第二行/);
  });
  await check('online to archive, partial pages, incremental update and network loss', async () => {
    await page();
    const req = await fakeSite();
    await open();
    await liveBoard();
    await clickOpenFirst();
    await p.locator('.post').first().waitFor();
    assert.equal(await p.locator('.post').count(), 20);
    await hit('订阅追更');
    await hit('保存归档');
    await hit(/^仅保存已读页面/);
    await btn('管理归档').waitFor();
    await hit('下一页');
    await p.locator('.post').first().waitFor();
    assert.equal(await pos(), '21');
    await hit('跳转楼层');
    await p.getByPlaceholder(/输入楼层/).fill('22');
    await hit('跳转');
    await p.context().setOffline(true);
    await p.getByText('本机副本', { exact: true }).waitFor();
    assert.equal(await pos(), '22');
    const length = req.length;
    await hit('返回');
    await hit('归档', p.locator('nav'));
    assert.equal(await p.locator('.entry').count(), 1);
    assert.match(await read('.entry'), /已存 2 \/ 2 页/);
    await p.locator('.entryMain').first().click();
    assert.equal(await pos(), '22');
    assert.equal(req.length, length);
    await p.context().setOffline(false);
    await p.getByText('X 岛在线', { exact: true }).waitFor();
    api.number = 43;
    await hit('管理归档');
    await hit(/^增量更新/);
    await p.waitForFunction(() => document.querySelector('.pageNum')?.textContent?.includes('/44'));
    await hit('跳转楼层');
    await hit('最新一楼');
    await p.locator('.post').first().waitFor();
    assert.equal(await pos(), '44');
    await hit('返回');
    await p
      .getByText(/已存 3 \/ 3 页/)
      .first()
      .waitFor();
    assert.equal(req.filter((q) => q.includes('&page=1') && q.includes('thread')).length, 1);
    api.number = 23;
  });
  await check('offline portable file and service worker relaunch', async () => {
    await page();
    let outgoing = 0;
    await p.route('**/*', (r) => {
      if (r.request().isNavigationRequest()) return r.continue();
      outgoing++;
      return r.abort();
    });
    await open(url + 'bodao-offline.html');
    assert.equal(outgoing, 0);
    await hit(/^继续阅读/);
    assert.equal(await pos(), '186');
    await p.close();
    await page(390, 844, 'allow');
    await open();
    await p.evaluate(() => navigator.serviceWorker.ready);
    await hit('归档', p.locator('nav'));
    await shot('archive');
    await p.context().setOffline(true);
    await p.reload();
    await hit(/^继续阅读/);
    assert.equal(await pos(), '186');
    assert.match(await read('.readerFilters'), /本机副本/);
  });
  await check('native bridge scope, permissions, channels, notifications, and no automatic post', async () => {
    await page();
    await p.addInitScript(() => {
      window.calls = [];
      window.Bodao = {
        send(raw) {
          const { id, cmd, data } = JSON.parse(raw);
          window.calls.push({ cmd, data });
          const device = {
            names: [],
            selected: -1,
            allowed: false,
            channels: { author: true, replies: true },
            scheduled: true,
          };
          const result =
            cmd === 'feeds'
              ? {
                  items: [
                    {
                      no: 71231001,
                      board: '综合版1',
                      author: 'TestPO',
                      po: true,
                      body: '原有一条',
                      time: '示例',
                      replies: 23,
                    },
                    {
                      no: 71233001,
                      board: '技术宅',
                      author: 'TestOP',
                      po: true,
                      body: '另有一条',
                      time: '示例',
                      replies: 7,
                    },
                  ],
                }
              : cmd === 'status' || cmd === 'configure'
                ? device
                : cmd === 'notices'
                  ? []
                  : cmd === 'check'
                    ? { changed: 0, failures: 0 }
                    : {};
          setTimeout(() => window.onBodao({ id, data: result }), 1);
        },
      };
    });
    await fakeSite();
    await open();
    await liveBoard();
    const cells = p.locator('.cell');
    await hit('订阅', cells.first());
    await hit('更多操作', cells.nth(1));
    await hit(/^加入单独提醒名单/);
    await hit('追更');
    await hit('导入 X 岛订阅');
    await p.waitForFunction(() => document.querySelectorAll('.entry').length === 2);
    await hit('导入 X 岛订阅');
    await showReminder();
    await toggle('自动检查新消息', true);
    const recent = () => p.evaluate(() => window.calls.filter((x) => x.cmd === 'configure').at(-1).data);
    assert.deepEqual((await recent()).follow, [71233001, api.id]);
    assert.deepEqual((await recent()).list, [api.second]);
    assert.equal((await recent()).all, true);
    await toggle('检查全部订阅', false);
    assert.equal((await recent()).all, false);
    await hit(/^订阅更新渠道/);
    await hit(/^PO 更新渠道/);
    await hit(/^发送本机测试通知/);
    await hit('立即检查');
    assert.deepEqual(
      await p.evaluate(() => window.calls.filter((c) => c.cmd === 'channel').map((c) => c.data.channel)),
      ['replies', 'author'],
    );
    assert.ok(
      await p.evaluate(
        () =>
          window.calls.some((c) => c.cmd === 'permission') &&
          window.calls.some((c) => c.cmd === 'check' && c.data.manual),
      ),
    );
    await p.evaluate((id) => window.onBodao({ cmd: 'open', data: { key: 'x' + id } }), api.second);
    await p.locator('.post').first().waitFor();
    assert.match(await read('.readHeader'), new RegExp(api.second));
    await p.locator('.replyBox').click();
    await p.locator('textarea').fill('草稿');
    await hit('选择饼干');
    await hit(/^登录获取饼干/);
    await hit(/^手动导入/);
    await hit(/^从二维码图片导入/);
    assert.deepEqual(
      await p.evaluate(() =>
        window.calls.filter((c) => ['login', 'import', 'qr', 'post'].includes(c.cmd)).map((c) => c.cmd),
      ),
      ['login', 'import', 'qr'],
    );
  });
} finally {
  await browser.close();
}
if (failures.length || err.length) {
  console.error('Failed scenarios:', failures, 'script errors:', err.slice(0, 4));
  process.exitCode = 1;
} else console.log('Browser and bridge tests passed.');
