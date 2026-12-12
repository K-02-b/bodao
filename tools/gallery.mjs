import { chromium } from 'playwright-core';
import { mkdirSync } from 'node:fs';
const folder = 'build/screens';
mkdirSync(folder, { recursive: true });
const b = await chromium.launch({
  executablePath: process.env.CHROMIUM || '/usr/bin/chromium',
  args: ['--disable-dev-shm-usage'],
});
const p = await b.newPage({
  locale: 'zh-CN',
  viewport: { width: 390, height: 844 },
  serviceWorkers: 'block',
  hasTouch: true,
  isMobile: true,
});
p.setDefaultTimeout(6500);
const click = async (name) =>
  p
    .getByRole('button', { name, exact: typeof name === 'string' })
    .first()
    .click();
const capture = async (key) => {
  await p.evaluate(async () => {
    await Promise.all(Array.from(document.images).map((im) => im.decode().catch(() => {})));
    await document.fonts.ready;
  });
  await p.mouse.move(2, 2);
  await p.screenshot({ path: folder + '/' + key + '.png', animations: 'disabled' });
};
try {
  await p.goto(process.env.BODAO_URL || 'http://127.0.0.1:3000/');
  await p.locator('.cell').first().waitFor();
  await capture('home');
  await click(/^继续阅读/);
  await capture('reader');
  await p.locator('.readerFilters button').first().click();
  await p.getByRole('switch', { name: '模拟断网' }).click();
  await capture('offline');
  await p.locator('.readerFilters button').first().click();
  await click(/^在线阅读/);
  await click('返回');
  await p.locator('nav').getByRole('button', { name: '归档' }).click();
  await capture('archive');
  await click('我的');
  await click(/^饼干管理/);
  await capture('cookies');
  await click('返回');
  await click(/^消息提醒/);
  await p.getByRole('switch', { name: '自动检查新消息' }).click();
  await p.getByRole('switch', { name: '检查全部订阅' }).click();
  await click(/^检查间隔/);
  await p.getByLabel(/自定义间隔/).fill('7');
  await capture('interval');
  await click('保存间隔');
  await click(/^单独提醒名单/);
  await p.getByRole('checkbox').filter({ hasText: '橘猫' }).click();
  await p.locator('.toast').waitFor({ state: 'hidden' });
  await capture('list');
  await click('完成');
  await capture('reminders');
  await click('返回');
  await click(/^消息中心/);
  await capture('inbox');
  await click('返回');
  await click('逛岛');
  await click(/^继续阅读/);
  await click('串菜单');
  await click(/^导出文字/);
  await capture('export');
  await click('关闭');
  await click('返回');
  await click('我的');
  await click('切换深色');
  await click('逛岛');
  await click(/^继续阅读/);
  await capture('night');
  console.log('Clean gallery screens captured');
} finally {
  await b.close();
}
