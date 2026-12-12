const labels = {
  'Android replies channel': '已注册「订阅更新」通知渠道',
  'Android PO channel': '已注册「PO 更新」通知渠道',
  'Keystore decryption': '使用 Android Keystore 解密测试饼干',
  'no secret in status': '账号状态只提供备注，未包含测试饼干的原值',
  'ciphertext at rest': '本机密文中找不到测试饼干及备注的明文',
  'duplicate import': '重复导入同一枚饼干只保留一条记录',
  'anonymous mode': '切回匿名后没有启用的饼干',
  'remove cookie': '移除测试饼干后列表为空',
  'native HTML parsing': '将 HTML 换行转为文本并移除脚本内容',
  'manual QR and account export parsing': '解析模拟的饼干二维码内容和账号导出页',
  'persisted 15 min Android minimum': '输入 7 分钟时，系统登记重启后仍有效的 15 分钟任务',
  '47 min reschedule': '改成 47 分钟时，后台任务周期同步变为 47 分钟',
  'empty manual list cancels': '切换到空的自选名单后取消后台任务',
  'dedicated list reschedules': '自选名单加入串后重新登记后台任务',
  'master off': '关闭自动检查后撤销任务',
  'system test notification sent': '已向系统发送普通测试通知',
  'PO notification sent': '已向系统发送 PO 更新通知',
  'both native notifications present': '在系统活动通知列表中找到两条通知并核对各自渠道',
  'native home and SQLite ready': '首页显示且已打开本机 SQLite 归档',
  'partial local copy': '确认整串有 218 楼，本机只保存了 206 楼',
  'demo board': '首页可显示虚构的体验区内容',
  'continue reading button': '能点开首页的「继续阅读」',
  'reading page ready': '读串页已完成定位',
  'exact floor pin': '续读位置为第 186 楼，原帖编号相符',
  'offline reading': '断网时切换到本机副本',
  'pin after disconnect': '断网后仍定位到同一楼及原帖',
  'floor 186 visible at top of viewport': '第 186 楼顶部与阅读区顶部的误差不超过 8 dp',
  'pin after reconnect': '恢复联网后仍停在第 186 楼',
  'system back returns to board': '使用系统返回键从读串页回到版面',
  'native profile to reminder settings': '从「我的」打开消息提醒',
  'scope switch': '页面显示「检查全部订阅」开关',
  'independent list mode': '关闭范围开关后进入单独名单模式',
  'auto switch on': '打开「自动检查新消息」后状态生效',
  'auto switch off': '关闭「自动检查新消息」后状态生效',
  'pick a separate thread': '可打开单独提醒名单并显示候选串',
  'watch changes independently of starring': '修改单独名单时星标订阅状态不变',
  'restore demo list': '可还原名单并退出编辑',
  'return to full subscription mode': '重新开启「检查全部订阅」后状态生效',
  'three account entry points': '饼干管理包含登录、手动导入和二维码图片三个入口',
  'all subscriptions render': '追更页能显示全部订阅和未读筛选入口',
  'unread subscriptions filter': '点「未读」能打开筛选结果并显示提醒范围',
  'restore subscription filter': '可返回全部订阅',
  'archive opens': '能打开本机归档页',
  'archive action fits on one line': '「补 12 楼」按钮显示完整，文字在一行内',
  'native search viewport': '打开本机搜索后仍有足够的阅读区域',
  'search saved posts': '搜索本机文字能找到示例串的第 186 楼',
  'new native draft': '发串入口打开原生编辑器',
  'demo draft saved without publication': '退出编辑后保留体验区草稿，没有发布',
  'export cached posts': '导出 206 楼，样例 JSON 中没有 userhash= 字样',
  'import backup preserves PO and IDs': '导回 JSON 后保留楼数、原帖编号和 PO 标记',
  'exporter page dictionary': '能导入 nmb-exporter 的分页字典',
  'flat JSON import': '能导入单串楼层数组',
  'subscription list includes the cached tail': '根据本机订阅生成查新范围和已缓存末楼的编号',
  'independent empty list stays empty': '空的单独名单不会改查全部订阅',
  'independent watch does not subscribe': '只设为提醒的串不会被自动订阅',
  'notification opens first unread': '打开通知的目标页时定位到第一条未读楼层',
  'read acknowledgement': '定位成功后消息转为已读',
  'a newer reply survives an older acknowledgement': '旧的已读回执不会覆盖较新的未读回复',
  'partial offline page leaves missing reply unread': '本机缺少目标楼层时保留未读状态',
  'no notification before permission': '未获系统通知权限时，测试通知不会发送',
};

const groups = new Map([
  ['persisted 15 min Android minimum', '后台任务与通知送达'],
  ['native home and SQLite ready', '续读、断网与返回'],
  ['native profile to reminder settings', '提醒名单与订阅'],
  ['archive opens', '归档、搜索与草稿'],
  ['subscription list includes the cached tail', '查新范围与未读定位'],
]);
function renderRun(run, index) {
  if (
    !Number.isInteger(run.api) ||
    run.checks[0] !== `tested Android API ${run.api}` ||
    run.checks.length !== run.passed
  ) {
    throw new Error('Unexpected Android test run');
  }
  const sections = [];
  const first = { title: '系统通知与饼干', offset: 0, items: [`确认系统版本为 API ${run.api}`] };
  sections.push(first);
  for (const [i, check] of run.checks.entries()) {
    if (!i) continue;
    if (groups.has(check)) sections.push({ title: groups.get(check), offset: i, items: [] });
    const label = labels[check];
    if (!Object.hasOwn(labels, check)) throw new Error('Missing label for ' + check);
    sections.at(-1).items.push(label);
  }
  if (sections.length !== groups.size + 1) throw new Error('Missing test group');
  const reports = sections
    .map(
      ({ title, items, offset }) => `<details><summary>${title}<span>${items.length} 项通过</span></summary>
  <ol start="${offset + 1}">${items.map((item) => '<li>' + item + '</li>').join('')}</ol></details>`,
    )
    .join('');
  const note = [
    run.forcedActivityRecreation ? '本轮还要求系统重建主界面，已核对新界面的数据库连接。' : '',
    run.repeatedSystemBackAfterDialog
      ? '模拟器的系统弹窗挡住了第一次返回操作。关闭弹窗后补按系统返回键，程序检测到版面恢复。'
      : '',
  ].join('');
  return `<section class="run" ${index ? 'hidden' : ''}>
    <p class="total">API ${run.api}　·　${run.passed} 项全部通过</p>
    ${note ? '<p class="stepNote">' + note + '</p>' : ''}
    ${reports}
  </section>`;
}

export function checkList(devices) {
  if (!devices.length) return '';
  const options = devices
    .map((run, i) => {
      if (!/^\d+L?$/.test(run.android)) throw new Error('Unexpected Android version');
      const permission = run.systemNotifications ? '已开启通知' : '未授权通知';
      return `<option value="${i}">Android ${run.android}　·　${permission}</option>`;
    })
    .join('');
  return `<div class="audit">
    <label for="version">逐项查看　<span>${devices.length} 轮实测</span></label>
    <select id="version">${options}</select>
    <div aria-live="polite">${devices.map(renderRun).join('')}</div>
  </div>`;
}
