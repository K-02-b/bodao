import { readFileSync as read, writeFileSync as write } from 'node:fs';
import { createHash } from 'node:crypto';
import { checkList } from './checklist.mjs';
const icon = 'data:image/svg+xml;base64,' + read('public/icon.svg').toString('base64');
const art = 'data:image/svg+xml;base64,' + read('public/media/cape.svg').toString('base64');
const checksum = createHash('sha256').update(read('release/Bodao-Android.apk')).digest('hex');
const review = JSON.parse(read('android/compatibility.json', 'utf8'));
const devices = review.apkSha256 === checksum ? review.runs : [];
const nativeViews = [
  ['home', '逛岛首页'],
  ['reader', '离线续读'],
  ['archive', '本机归档'],
  ['cookies', '饼干管理'],
  ['reminders', '消息提醒'],
  ['list', '单独提醒名单'],
];
const tabletViews = [
  ['wide-reader', '断网后读第 186 楼'],
  ['wide-archive', '浏览离线归档'],
  ['wide-custom', '输入 7 分钟'],
  ['wide-saved', '查看保存结果'],
];
const nativeMarkup = (views) =>
  views
    .map(
      ([file, caption]) =>
        `<button class="shot" aria-label="放大${caption}截图"><img loading="lazy" src="data:image/png;base64,${read('android/screenshots/' + file + '.png').toString('base64')}" alt="${caption}"><span>${caption}　↗</span></button>`,
    )
    .join('');
const systems = [...new Set(devices.map((s) => s.api))];
const rebuilt = [
  ...new Set(devices.filter((s) => s.forcedActivityRecreation).map((s) => 'Android ' + s.android)),
];
const lifecycleNote = rebuilt.length
  ? rebuilt.join('、') + ' 还单独触发了主界面重建，确认新界面能重新打开本机数据库、归档和消息设置。'
  : '';
const resultCell = (run) => (run ? '<td class="pass">通过 ' + run.passed + ' 项</td>' : '<td>未测试</td>');
const results = systems
  .map((api) => {
    const tests = devices.filter((s) => s.api === api);
    const d = tests[0].display;
    const size = d ? '<small>' + d.widthPx + ' × ' + d.heightPx + '</small>' : '';
    const granted = resultCell(tests.find((s) => s.systemNotifications));
    const denied = api >= 33 ? resultCell(tests.find((s) => !s.systemNotifications)) : '<td>无需申请</td>';
    return (
      '<tr><th scope="row"><span>Android ' +
      tests[0].android +
      '</span>' +
      size +
      '</th><td>' +
      api +
      '</td>' +
      granted +
      denied +
      '</tr>'
    );
  })
  .join('');
const screens = [
  [
    'home',
    '逛岛',
    '从上次读到的楼层继续',
    '左上角切换体验区和 X 岛。体验区使用虚构的岛民和帖子，可放心试发。切换到 X 岛后隐藏示例串和示例未读数。',
    '按住串卡片可以直接订阅、存到本机，或加入单独提醒名单。返回时保留版面位置。',
  ],
  [
    'reader',
    '读长串',
    '串号、楼号和进度放在一起',
    '打开《在海边开一家旧书店》会从第 186 楼继续。轻点右侧书签给这一楼命名，点引用先看原文，点底部数字跳转到指定页或楼层。',
    '开启「只看 PO」保留原楼号。串内搜索覆盖已经载入或归档的正文。',
  ],
  [
    'offline',
    '断网续读',
    '断网时，第 186 楼仍是第 186 楼',
    '阅读栏的绿色状态会变为橙色「本机副本」。同一串以楼号和段内偏移记忆当前位置，在线与本机使用同一套书签。',
    '示例串在线有 218 楼，本机初始只存了 206 楼。断网时不伪造缺失的 12 楼，联网后可以补齐。',
  ],
  [
    'archive',
    '本机归档',
    '先保存已读页面，再决定是否存整串',
    '真实串可以只保存已加载页，也可按页归档。中断后保留已完成页，再次运行先核对末页，再补齐缺页。',
    '通过右上角导入 nmb-reader 或 nmb-exporter 的单串 JSON。接回原串前核对串首信息，保留独立的导入副本。',
  ],
  [
    'cookies',
    '饼干管理',
    '登录获取和自行导入都保留',
    '在安卓设备上选择手动粘贴、从相册识别饼干二维码，或用 X 岛邮箱、密码和本人填写的验证码登录，按编号选择一枚已有饼干。',
    '密钥由 Android Keystore 保护。可以保存多枚，只启用一枚。切回匿名或移除本机记录不会修改原站账号。',
  ],
  [
    'reminders',
    '提醒范围',
    '一个开关，切换两份名单',
    '开启「检查全部订阅」会检查本机订阅的所有真实串。关闭后只检查单独提醒名单。切换保留两份列表和查新进度。',
    '总开关默认关闭。点击立即检查可单次执行。开启后可为普通订阅更新和 PO 更新分别设定系统声音与振动。',
  ],
  [
    'list',
    '单独名单',
    '关心一条串，不必先订阅',
    '从已订阅、已浏览或已归档的串中勾选，也可以输入串号。增删名单不会取消订阅，空名单不会回退到全部订阅。',
    '从「追更」右上角可一次性合并自己的 X 岛订阅。重复的串自动去重，订阅 ID 用完即丢弃。',
  ],
  [
    'interval',
    '自定义间隔',
    '前台和后台，分别多久检查一次？',
    '前台可填写 1 到 1440 分钟。图中输入 7 分钟，Android 后台按至少 15 分钟注册。输入 47 分钟，后台按 47 分钟注册。',
    '检查由手机主动发起。系统休眠、网络状态和省电策略可能使任务延后。网页需要保持页面可见。',
  ],
  [
    'inbox',
    '消息中心',
    '一条串只占一行',
    '可按新回复数、PO 回复数或新文字数触发。满足任一已启用条件即通知，未达阈值的变化会累计。同一串连续更新合并未读数。',
    '点开消息定位第一条未读楼层。未授权系统通知仍可查看应用内消息。锁屏通知隐藏正文和发言身份。',
  ],
  [
    'export',
    '导出',
    '文字、楼号和引用可带走',
    '可以导出本机副本或当前已加载的内容，支持 JSON、Markdown 与 TXT。仅导出 PO 时保留选中楼层的原始帖子编号。',
    '导出文件中的 cookie 字段记录楼层公开显示 ID，文件不包含登录饼干或账号密码。在线图片与附件需要到原站查看。',
  ],
  [
    'night',
    '夜读',
    '让长串读起来更轻松',
    '深色、降低亮度、字号、行距和隐藏配图独立设置。屏蔽整串或公开发言 ID 后，可在「阅读与屏蔽设置」中解除。',
    '页面使用系统中文字体。图片为体验区演示素材，真实内容按纯文字展示。',
  ],
];
const paint = (s, i) => `<section class="panel" id="p${i}" ${i ? 'hidden' : ''}>
 <figure><img width="390" height="844" src="data:image/png;base64,${read('build/screens/' + s[0] + '.png').toString('base64')}" alt="泊岛 · ${s[1]}屏幕"></figure>
 <div class="story"><span class="small">${String(i + 1).padStart(2, '0')} ／ ${screens.length}　 ${s[1]}</span><h2>${s[2]}</h2><p>${s[3]}</p><p>${s[4]}</p>
 <div class="steps"><button data-dir="-1" aria-label="上一个界面">←</button><button data-dir="1">${i === screens.length - 1 ? '回到逛岛' : '下一屏　' + screens[i + 1][1]}　→</button></div></div></section>`;
const page = `<!doctype html><html lang="zh-CN"><head><meta charset="utf-8">
 <meta name="viewport" content="width=device-width,initial-scale=1"><meta name="referrer" content="no-referrer">
 <title>泊岛 · 移动端设计与使用说明</title><link rel="icon" href="${icon}"><style>
 *{box-sizing:border-box}body{margin:0;font:16px/1.8 system-ui,"PingFang SC","Microsoft YaHei",sans-serif;color:#1b2940;background:#f8fafd}a,button{font:inherit;color:#235ed4;text-decoration:none;cursor:pointer}button{border:0;background:none}button:focus-visible,a:focus-visible{outline:3px solid #ffab50;outline-offset:2px}a:hover{text-decoration:underline}
 header,main,footer{max-width:1100px;margin:auto;padding:0 32px}header,footer,.steps,.links,.logo{display:flex;align-items:center}header,footer{justify-content:space-between;gap:12px}header{height:82px}.logo{gap:9px;font-weight:800;font-size:23px}.logo img{border-radius:10px;width:34px}.links{gap:24px;font-size:14px;font-weight:600}
 .hero{background:#e5f2ff url('${art}') right center/auto 100% no-repeat;position:relative;isolation:isolate;border-radius:26px;overflow:hidden;padding:44px 42px;min-height:274px;display:flex;justify-content:center;align-items:flex-start;flex-direction:column}
 .hero:before{position:absolute;content:'';inset:0;background:linear-gradient(90deg,#e5f2ff 15%,#e5f2ffdd 35%,transparent 66%);z-index:-1}
 h1,h2,h3,p{margin:0}h2{text-wrap:balance}h1{font-size:clamp(28px,4.2vw,44px);line-height:1.24;letter-spacing:-.03em;margin:12px 0 14px}p,li,td{color:#4c5e77}h2{font-size:28px;line-height:1.42;margin:12px 0 18px}.small{font-size:13px;font-weight:700;color:#225fd7;letter-spacing:.04em}
 nav{display:flex;overflow:auto;white-space:nowrap;gap:5px;padding:22px 0 16px;position:sticky;top:0;background:#f8fafd;z-index:2;scrollbar-width:thin}nav button,.steps button{color:#4e607d;border-radius:12px;padding:8px 12px;flex:none;font-size:14px;font-weight:550}nav button[aria-pressed=true],.cta{background:#306bf3;color:white}.cta{padding:8px 15px;border-radius:12px;}
 .panel:not([hidden]){display:grid;align-items:center;grid-template-columns:44% 1fr;gap:2%;border:1px solid #e5edf8;background:linear-gradient(115deg,#e9f1fc,#fff 62%);border-radius:26px;padding:40px 36px;min-height:675px}
 figure{margin:0 auto;width:min(100%,282px);padding:7px;border-radius:32px;background:#1a2535;box-shadow:0 18px 38px #28395729}
 figure img{display:block;width:100%;height:auto;border-radius:25px;background:white}
 .story{max-width:465px;padding:18px}.story h2{font-size:clamp(24px,3.5vw,36px)}.story p{margin-bottom:15px}.steps{gap:8px;margin-top:30px}.steps button{background:#edf3ff;color:#265eda}.steps button:hover{background:#d9e8ff}
 article{margin:54px 0 12px}table{border-collapse:collapse;width:100%;text-align:left;font-size:15px}td,th{vertical-align:top;padding:14px 12px;border-bottom:1px solid #e2e9f3}thead{background:#e9f1fc}tbody th{min-width:85px}li{padding:3px 0}ul,ol{padding-left:24px}
 .refs{display:grid;grid-template-columns:1fr 1fr;gap:22px 50px}.refs section{border-top:1px solid #dbe6f6;padding-top:14px}.refs p{font-size:15px;margin-top:4px}
 .note{padding:18px 22px;background:#eaf2ff;border-radius:18px;margin-top:22px;color:#3d536e;font-size:14px}code{word-break:break-all;font-size:13px;user-select:all}
 footer{padding-block:36px;font-size:13px;color:#64758f}
 .overview{display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:4px;margin-top:22px;color:#627491;font-size:14px}.overview a{font-weight:600}
 #panels{scroll-margin-top:85px}article{scroll-margin-top:18px}#compat table{margin-top:22px}#compat small{display:block;color:#627491;font-weight:450;font-size:12px;white-space:nowrap}.raw{font-size:14px;margin-top:14px}td.pass{color:#187358;font-weight:650}
 .audit{background:#fff;border:1px solid #d7e3f2;border-radius:18px;padding:20px clamp(12px,3vw,24px);margin-top:20px}.audit label{display:block;font-size:17px;font-weight:650;margin-bottom:10px}.audit label span,.stepNote{color:#566984;font-size:14px;font-weight:450}.audit .stepNote{margin:0 0 12px;font-size:14px}.audit select{border:1px solid #c6d8f5;border-radius:10px;background:#f6faff;color:#1a4dbc;width:min(100%,360px);padding:8px;font:inherit;min-height:46px}.audit summary{cursor:pointer;padding:11px 0;font-weight:600;font-size:15px}.audit summary span{float:right;color:#187358;font-size:13px;font-weight:500}.audit ol{font-size:14px;line-height:1.6;color:#374c65;list-style:decimal;padding-left:34px;margin:0 0 15px}.audit li{margin:7px 0}.audit li::marker{font-variant-numeric:tabular-nums;color:#567499}.audit details{border-top:1px solid #e1e9f5}.audit details[open] summary{color:#235ed4}.audit .total{font-size:14px;font-weight:600;color:#187358;margin:8px 0 14px}.audit :focus-visible{outline:3px solid #ffab50;outline-offset:2px}
 .nativeGrid{display:grid;grid-template-columns:repeat(3,1fr);gap:18px;padding-top:22px}.shot{background:#eaf2ff;border:1px solid #dfe9fb;padding:20px 10px 14px;border-radius:22px;display:flex;align-items:center;flex-direction:column;gap:14px;font-size:14px;font-weight:600}.shot img{display:block;width:80%;max-width:232px;border-radius:15px;box-shadow:0 7px 21px #25498b21}.shot:hover{background:#dceaff}
 .wideTitle{margin:32px 0 8px}.wideGrid{grid-template-columns:repeat(4,1fr);gap:12px}.wideGrid .shot img{width:97%;border-radius:10px}.wideGrid .shot{padding:12px 5px;font-size:13px;gap:10px}
 #zoom{border:0;padding:0;border-radius:18px;max-width:min(94vw,510px);max-height:94dvh;background:white}#zoom img{display:block;max-height:93dvh;max-width:100%;height:auto}#zoom::backdrop{background:#0d1f3fcc}#zoom button{display:grid;place-items:center;position:absolute;right:7px;top:6px;background:#1c355c;color:white;border-radius:50%;width:34px;height:34px;font-size:22px;line-height:1}
 @media(max-width:770px){.overview{font-size:13px;margin-top:15px}.nativeGrid{grid-template-columns:repeat(2,1fr);gap:8px}.shot{padding:9px 5px 7px;font-size:12px;gap:7px;border-radius:14px}.shot img{width:94%;border-radius:11px}.wideGrid .shot{font-size:12px;gap:8px}.wideGrid .shot img{width:95%}#compat th:first-child{min-width:86px}header,main,footer{padding-inline:17px}header{height:68px}.hero{padding:28px 22px 142px;background-size:auto 54%;background-position:right bottom}.hero:before{background:linear-gradient(180deg,#e5f2ff 50%,transparent 65%)}.hero p{font-size:14px}.links{gap:10px;font-size:13px}.logo{font-size:20px}.panel:not([hidden]){display:flex;flex-direction:column;padding:24px 12px;gap:26px}.story{padding:0 10px}.story p{font-size:15px}.story h2{font-size:24px}.refs{grid-template-columns:1fr}figure{width:min(100%,258px)}td,th{font-size:13px;padding:10px 6px}tbody th{min-width:64px}article{margin-top:40px}h2{font-size:24px}.steps{margin-top:16px}}
 @media print{nav,.steps,.links{display:none}.panel,.panel[hidden]{page-break-before:always;display:flex!important;align-items:center;gap:25px;break-inside:avoid}figure{width:260px;flex:none;box-shadow:none}article{break-inside:avoid}}
 </style></head>
 <body><header><div class="logo"><img src="${icon}" alt="">泊岛</div><div class="links" data-live><a href="./">打开原型</a><a class="cta" href="./Bodao-Android.apk" download>下载测试版</a></div></header>
 <main><div class="hero"><span class="small">移动端设计与使用说明　·　0.1.0</span><h1>逛到哪一楼，<br>离线就从哪一楼读。</h1><p>匿名版阅读器 · 支持 Android 10 及以上</p></div>
 <div class="overview"><span>以下 11 屏取自网页交互原型</span><div><a href="#native">Android 截图</a>　<a href="#compat">兼容性实测</a></div></div>
 <div id="walkthrough"><nav aria-label="选取界面">${screens.map((s, i) => `<button data-index="${i}" aria-pressed="${!i}">${s[1]}</button>`).join('')}</nav>
 <div id="panels">${screens.map(paint).join('')}</div></div>
 <article id="native"><span class="small">ANDROID　·　原生界面</span><h2>安装后看到的泊岛</h2><p>前六张是 Android 10 模拟器上的实测截图。原生版使用系统控件和 SQLite，排版与上方原型略有不同。点图可以放大。</p>
 <div class="nativeGrid">${nativeMarkup(nativeViews)}</div>
 <h3 class="wideTitle">Android 12L · 600 × 960 宽屏</h3>
 <p>模拟器已切到飞行模式。打开本机副本后，第 186 楼仍在阅读区顶部。在消息提醒里输入 7 分钟，系统键盘弹出后仍能保存。设置页会分别显示前台间隔和后台下限。</p>
 <div class="nativeGrid wideGrid">${nativeMarkup(tabletViews)}</div>
 <dialog id="zoom"><button type="button" aria-label="关闭大图">×</button><img alt=""></dialog></article>
 <article><span class="small">01　从体验区开始</span><h2>先试这三件事</h2><ol>
 <li>打开「继续阅读」，点阅读页的来源标记，选择「离线阅读」。网页中开启「模拟断网」。检查第 186 楼是否仍在眼前。恢复联网后，点归档图标补齐新楼。</li>
 <li>进入「我的 → 消息提醒」，关闭「检查全部订阅」，把橘猫串加进名单，再切换两次。橘猫仍在提醒名单里，订阅状态保持不变。</li>
 <li>在「追更」里打开消息，点进一条串。为喜欢的楼层保存命名书签，到「归档 → 书签」中重新打开。</li>
 </ol></article>
 <article><span class="small">02　使用范围</span><h2>选择适合你的版本</h2>
 <table><thead><tr><th>能力</th><th>Android 测试版</th><th>网页预览</th><th>单文件离线版</th></tr></thead>
 <tbody>
 <tr><th>逛岛</th><td>原站直连，支持匿名和饼干</td><td>匿名读取公开文字</td><td>体验区和本机文件</td></tr>
 <tr><th>发串、回复</th><td>原生确认后提交文字</td><td>体验区试发，真实内容转到原站</td><td>体验区试发</td></tr>
 <tr><th>查新</th><td>前台与系统后台任务</td><td>页面可见时检查</td><td>仅演示</td></tr>
 <tr><th>文件</th><td colspan="3">单串 JSON 导入上限为 Android 32 MiB、网页 64 MiB。支持 JSON、Markdown、TXT 导出。本机归档、书签和进度在各自环境独立保存。</td></tr>
 </tbody></table>
 <p class="note">真实登录、导入订阅和发帖均需用户主动操作。浏览器预览与离线 HTML 不接收秘密信息。迁移或卸载前先导出，清理应用数据或浏览器站点数据会移除本机记录。</p>
 </article>
 <article><span class="small">03　提醒规则</span><h2>整份订阅或一份自选名单</h2>
 <p>例如你订阅了 A、B、C 三串，单独名单选了 B、D。打开范围开关会检查 A、B、C，关闭会检查 B、D。D 无需先订阅。示例串和未接回原站的导入副本不发起查新请求。</p>
 <ul><li>首次检查以加入列表时的进度为起点。不确定起点时先记录现状，防止把旧楼都推送一遍。</li>
 <li>只想等楼主更新时，将 PO 新增回复设为 1，另外两项填 0。同一轮达到多个条件也只提醒一次。</li>
 <li>检查按串进行并限制访问频率。大型列表会保存进度，下一轮继续。系统后台任务只检查更新，整串补档需要保持应用打开。</li>
 <li>想先试通知时，进入「我的 → 消息提醒」，允许 Android 系统通知，再点「发送本机测试通知」。无需登录或订阅，也不会请求原站。若没看到通知，请检查系统权限和「订阅更新渠道」。</li></ul>
 </article>
 <article id="compat"><span class="small">04　兼容性与验证</span><h2>从 Android 10 开始</h2>
 <p>安装包面向 Android 10 及以上，使用 Android 17 SDK 编译。Android 13 起首次开启自动检查时按需请求系统通知权限。旧系统使用传统返回键，新版系统通过返回手势接口处理页面导航。选文件、读二维码和导出均走系统文件选择器。</p>
 ${devices.length ? `<table><thead><tr><th>系统</th><th>API</th><th>通知已开启</th><th>通知未授权</th></tr></thead><tbody>${results}</tbody></table>` : ''}
 ${checkList(devices)}
 <p class="note">系统名下方为模拟器的屏幕像素尺寸。上表仅汇总与当前 APK 的 SHA-256 一致、所有检查都通过的 AOSP x86_64 模拟器记录。Android 10 至 12L 无需申请运行时通知权限。${lifecycleNote}测试使用虚构数据，未用真实账号登录或发言，未验证各厂商真机的长期后台表现。</p>
 ${devices.length ? '<p class="raw" data-live><a href="./android-checks.json" download>下载逐项检查记录（JSON）↓</a></p>' : ''}
 </article>
 <article><span class="small">05　参考来源</span><h2>哪些体验保留下来</h2>
 <div class="refs">
 <section><a href="https://github.com/orzogc/xdnmb">霞岛 · xdnmb ↗</a><p>多标签续读、订阅、历史记录，以及登录获取已有饼干的交互。另核对了 <a href="https://github.com/orzogc/xdnmb_api">xdnmb_api</a> 的原站请求格式。</p></section>
 <section><a href="https://github.com/MisoraRin/DawnIsland">黎明岛 · DawnIsland ↗</a><p>引用预览和消息提醒。结合 <a href="https://github.com/yudanhezhongweijie/DawnIslandK">DawnIslandK</a> 的通知记录设计，按串合并未读消息。</p></section>
 <section><a href="https://landao.app/">蓝岛 ↗</a><p>参考公开产品定位，采用紧凑的时间线、单手可及的操作栏和简洁的排版。未依赖其源码。</p></section>
 <section><a href="https://github.com/K-02-b/nmb-reader">nmb-reader ↗</a>　<a href="https://github.com/K-02-b/nmb-exporter">nmb-exporter ↗</a><p>对齐单串文字归档、楼号、PO 标记和 JSON 输入格式。手机中的数据独立保存在本机。</p></section>
 </div>
 <div class="note">测试签名 · app.bodao.mobile · v0.1.0<br>APK SHA-256　<code>${checksum}</code></div></article>
 </main>
 <footer><span><a href="https://github.com/K-02-b/bodao" target="_blank" rel="noopener noreferrer">泊岛 · K-02-b/bodao ↗</a>　·　<a href="https://github.com/K-02-b/bodao/blob/main/LICENSE" target="_blank" rel="noopener noreferrer">AGPL-3.0</a></span><div class="links" data-live><a href="./bodao-offline.html" download>离线体验版</a><a href="./bodao-source.zip" download>项目源码</a><a href="./SHA256SUMS.txt" download>校验值</a></div></footer>
 <script>
 if(!['https:','http:'].includes(location.protocol))document.querySelectorAll('[data-live]').forEach(a=>a.style.display='none');
 const version=document.getElementById('version');
 function chooseRun(){if(version)document.querySelectorAll('.run').forEach((r,i)=>{r.hidden=i!==version.selectedIndex})}
 if(version) {
   version.addEventListener('change',chooseRun);
   window.addEventListener('pageshow',chooseRun);
 }
 const buttons=[...document.querySelectorAll('[data-index]')], panels=[...document.querySelectorAll('.panel')];
 const zoom=document.querySelector('#zoom');
 document.querySelectorAll('.shot').forEach(b=>b.addEventListener('click',()=>{
   const src=b.querySelector('img'), full=zoom.querySelector('img');
   full.alt=src.alt;full.src=src.src;zoom.showModal()
 }));
 zoom.addEventListener('click',()=>zoom.close());
 let current=0;
 function show(next,scroll){
  current=(next+buttons.length)%buttons.length;
  panels.forEach((p,i)=>{p.hidden=i!==current;buttons[i].setAttribute('aria-pressed',String(i===current))});
  buttons[current].scrollIntoView({inline:'nearest',block:'nearest'});
  if(scroll&&innerWidth<771)document.getElementById('panels').scrollIntoView({block:'start'});
 }
 buttons.forEach((b,i)=>b.onclick=()=>show(i,false));
 for(const b of document.querySelectorAll('[data-dir]'))b.onclick=()=>show(current+Number(b.dataset.dir),true);
 document.addEventListener('keydown',e=>{if(zoom.open||e.target===version||document.getElementById('walkthrough').getBoundingClientRect().bottom<1)return;if(e.key==='ArrowLeft'||e.key==='ArrowRight')show(current+(e.key==='ArrowLeft'?-1:1),false)});
 </script></body></html>`;
write('release/design.html', page);
write(
  'release/android-checks.json',
  JSON.stringify({ apkSha256: checksum, environment: review.environment, runs: devices }, null, 2) + '\n',
);
console.log('Design guide:', screens.length, 'screens.');
