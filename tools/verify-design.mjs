import { chromium } from 'playwright-core';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import assert from 'node:assert/strict';
const review = JSON.parse(readFileSync('android/compatibility.json', 'utf8'));
const digest = createHash('sha256').update(readFileSync('release/Bodao-Android.apk')).digest('hex');
const runs = review.apkSha256 === digest ? review.runs : [];
const systems = new Set(runs.map((s) => s.api));
const published = JSON.parse(readFileSync('release/android-checks.json', 'utf8'));
assert.equal(published.apkSha256, digest);
assert.deepEqual(published.runs, runs);
const url = new URL('design.html', process.env.BODAO_URL || 'http://127.0.0.1:3000/').href;
const browser = await chromium.launch({ executablePath: process.env.CHROMIUM || '/usr/bin/chromium' });
const errors = [];
async function checkPage(width, height, location) {
  const page = await browser.newPage({ viewport: { width, height }, locale: 'zh-CN', serviceWorkers: 'block' });
  page.setDefaultTimeout(8000);
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('request', (r) => {
    if (r.url().startsWith('http') && r.url() !== url)
      errors.push('Unexpected request ' + r.url().split('?')[0]);
  });
  if (location) await page.goto(location);
  else {
    await page.context().setOffline(true);
    await page.setContent(readFileSync('release/design.html', 'utf8'));
  }
  await page.evaluate(() => document.fonts.ready);
  const panel = page.locator('.panel:visible');
  const nav = page.locator('nav button');
  const shot = page.locator('.shot');
  const zoom = page.locator('dialog#zoom');
  const rows = page.locator('#compat tbody tr');
  assert.equal(await nav.count(), 11);
  assert.equal(await shot.count(), 10);
  assert.equal(await page.locator('.wideGrid .shot').count(), 4);
  assert.equal(await rows.count(), systems.size);
  assert.equal(await page.locator('td.pass').count(), runs.length);
  assert.equal(await page.locator('code').innerText(), digest);
  for (const run of runs) {
    const row = rows.filter({
      has: page.getByText('Android ' + run.android, { exact: true }),
    });
    assert.equal(await row.count(), 1);
    if (run.display)
      assert.equal(
        await row.locator('th small').innerText(),
        run.display.widthPx + ' × ' + run.display.heightPx,
      );
    assert.equal(await row.locator('td').first().innerText(), String(run.api));
    assert.equal(
      await row
        .locator('td')
        .nth(run.systemNotifications ? 1 : 2)
        .innerText(),
      '通过 ' + run.passed + ' 项',
    );
  }
  const picker = page.locator('#version');
  assert.equal(await picker.locator('option').count(), runs.length);
  for (const [i, run] of runs.entries()) {
    await picker.selectOption(String(i));
    const active = page.locator('.run:visible');
    assert.equal(await active.count(), 1);
    assert.match(
      await active.locator('.total').textContent(),
      new RegExp('API ' + run.api + '.*' + run.passed + ' 项全部通过'),
    );
    assert.equal(await active.locator('details').count(), 6);
    const report = await active.evaluate((el) => {
      const items = [];
      for (const list of el.querySelectorAll('ol')) {
        if (list.start !== items.length + 1) throw new Error('Numbering error');
        items.push(...[...list.querySelectorAll('li')].map((li) => li.textContent));
      }
      return { items, note: el.querySelector('.stepNote')?.textContent ?? '' };
    });
    assert.equal(report.items.length, run.passed);
    assert.equal(new Set(report.items).size, run.passed);
    assert.equal(
      report.items.some((t) => t.includes('两条通知')),
      run.systemNotifications,
    );
    assert.equal(
      report.items.some((t) => t.includes('不会发送')),
      !run.systemNotifications,
    );
    assert.equal(report.note.includes('补按系统返回键'), Boolean(run.repeatedSystemBackAfterDialog));
    assert.equal(report.note.includes('重建主界面'), Boolean(run.forcedActivityRecreation));
  }
  if (runs.length) {
    const detail = page.locator('.run:visible details').nth(1);
    await detail.locator('summary').click();
    assert.ok(await detail.locator('li').first().isVisible());
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth <= 1));
    await detail.locator('summary').click();
    assert.equal(await detail.locator('li').first().isVisible(), false);
    await picker.selectOption('0');
  }
  if (!location) {
    assert.equal(await page.locator('[data-live]:visible').count(), 0);
  } else {
    assert.equal(await page.locator('[data-live]:visible').count(), runs.length ? 3 : 2);
    if (runs.length)
      assert.equal(await page.locator('#compat a[download]').getAttribute('href'), './android-checks.json');
  }
  for (let i = 0; i < 11; i++) {
    await nav.nth(i).click();
    assert.equal(await panel.count(), 1);
    assert.equal(await nav.nth(i).getAttribute('aria-pressed'), 'true');
    assert.equal(await panel.getAttribute('id'), 'p' + i);
    assert.ok(
      await panel.locator('img').evaluate(async (img) => {
        await img.decode();
        return img.naturalWidth === 390 && img.naturalHeight === 844;
      }),
      'web screenshot ' + i,
    );
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - innerWidth);
    assert.ok(overflow <= 1, 'width ' + width + ', panel ' + i + ', overflow ' + overflow + 'px');
  }
  await page.keyboard.press('ArrowRight');
  assert.equal(await panel.getAttribute('id'), 'p0');
  await page.keyboard.press('ArrowLeft');
  assert.equal(await panel.getAttribute('id'), 'p10');
  await panel.locator('[data-dir="1"]').click();
  assert.equal(await panel.getAttribute('id'), 'p0');
  for (let i = 0; i < 10; i++) {
    const btn = shot.nth(i);
    await btn.click();
    assert.equal(await zoom.isVisible(), true);
    const img = zoom.locator('img');
    assert.equal(await img.getAttribute('alt'), await btn.locator('img').getAttribute('alt'));
    assert.ok(
      await img.evaluate(async (e) => {
        await e.decode();
        const rect = e.getBoundingClientRect();
        return (
          e.naturalWidth > 300 &&
          e.naturalHeight > 600 &&
          rect.right <= innerWidth + 1 &&
          rect.bottom <= innerHeight + 1
        );
      }),
    );
    if (i % 2 === 0) await page.keyboard.press('Escape');
    else await zoom.locator('button').click();
    assert.equal(await zoom.isVisible(), false);
  }
  assert.deepEqual(errors, []);
  await page.close();
  console.log(
    'PASS',
    width,
    'px',
    !location ? 'offline document' : 'served',
    '11 views / 10 Android screenshots /',
    systems.size,
    'Android versions',
  );
}
try {
  for (const [width, height] of [
    [320, 640],
    [360, 800],
    [390, 844],
    [412, 915],
    [768, 1024],
    [1024, 768],
    [1440, 960],
  ])
    await checkPage(width, height, url);
  await checkPage(390, 844, null);
  const page = await browser.newPage({
    viewport: { width: 390, height: 844 },
    locale: 'zh-CN',
    serviceWorkers: 'block',
  });
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('request', (req) => {
    if (req.url().startsWith('http')) errors.push('Unexpected external request');
  });
  await page.context().setOffline(true);
  await page.setContent(readFileSync('release/bodao-offline.html', 'utf8'));
  await page
    .getByRole('button', { name: /^继续阅读/ })
    .first()
    .click({ timeout: 6000 });
  await page.locator('.readerFilters').waitFor({ timeout: 6000 });
  assert.deepEqual(errors, []);
  console.log('PASS local offline launch and continue reading without network');
  await page.close();
} finally {
  await browser.close();
}
