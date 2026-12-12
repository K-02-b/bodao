// Optional, anonymous, user-initiated. Keep live content out of logs and screenshots.
import { chromium } from 'playwright-core';
import assert from 'node:assert/strict';
const b = await chromium.launch({ executablePath: process.env.CHROMIUM || '/usr/bin/chromium' });
try {
  const ctx = await b.newContext({
    viewport: { width: 390, height: 844 },
    locale: 'zh-CN',
    serviceWorkers: 'allow',
  });
  const p = await ctx.newPage();
  p.setDefaultTimeout(27000);
  let count = 0;
  p.on('request', (r) => {
    if (new URL(r.url()).pathname.startsWith('/read/')) {
      assert.equal(r.method(), 'GET');
      assert.equal(r.headers()['cookie'], undefined);
      count++;
    }
  });
  await p.goto(process.env.BODAO_URL || 'http://127.0.0.1:3000/');
  await p.evaluate(() => navigator.serviceWorker.ready);
  await p.getByRole('button', { name: '体验区', exact: true }).click();
  await p.getByRole('button', { name: /^X 岛在线/ }).click();
  await p.locator('.cell').first().waitFor();
  const list = await p.locator('.cell').count();
  const first = p.locator('.cell').first();
  const id = await first.locator('.number').innerText();
  await first.locator('.bodyTap').click();
  await p.locator('article.post').first().waitFor();
  const original = await p.locator('.post .text').allInnerTexts();
  assert.ok((await p.locator('.readCaption').innerText()).includes(id));
  await p.getByRole('button', { name: '保存归档' }).click();
  await p.getByRole('button', { name: /仅保存已读页面/ }).click();
  await p.getByRole('button', { name: '管理归档' }).waitFor();
  await p.getByRole('button', { name: '跳转楼层' }).click();
  const floor = Math.min(3, original.length);
  await p.getByPlaceholder(/输入楼层/).fill(String(floor));
  await p.getByRole('button', { name: '跳转', exact: true }).click();
  await p.waitForTimeout(360);
  await ctx.setOffline(true);
  await p.getByText('本机副本', { exact: true }).waitFor();
  await p.reload();
  await p.locator('.banner').click();
  await p.locator('article.post').first().waitFor();
  assert.equal(await p.locator('.pageNum b').innerText(), String(floor));
  assert.ok(JSON.stringify(original) === JSON.stringify(await p.locator('.post .text').allInnerTexts()));
  assert.equal(count, 2);
  console.log(
    'PASS anonymous board + first thread:',
    list,
    'cards rendered,',
    original.length,
    'posts archived, matched offline text and floor',
    floor,
    'after reload. Requests:',
    count,
  );
} finally {
  await b.close();
}
