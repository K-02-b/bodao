# 交互试用版验证记录

基线 `bf37ffb`，产品变更 `62ec04a`。原版网页 9 组 Chromium 测试和原生 62 项规则均通过。实测原版从第 186 楼翻到下一页再回来会回到 181 楼。引用定位后没有原位置返回入口。底部数字表示楼层，箭头却按页前进。安卓原版卡片的回复按钮只打开读串页。

新版首页可用底栏选版。点卡片正文读串，点回复数直达编辑，长按保留菜单。读串页分别点楼层和页码跳转，引用预览可回复或定位，返回恢复偏移和 PO 筛选。操作参考见 README 顶部。

## 本轮通过的检查

| 检查 | 命令及覆盖 |
| --- | --- |
| 原生规则 | `npm run test:native` 通过 66 项，含新加的页面记位、筛选隔离、嵌套引用及历史上限 |
| 安卓构建 | `npm run build:android` 和 `PREVIEW=yes npm run build:android` 完成。脚本验证 v2、v3 签名和 zipalign。两种 QA APK 均可构建 |
| 网页及匿名预览 | `npm run build`，本地 `python3 server.py --port 31487`，配置 `CHROMIUM` 后 `BODAO_URL=http://127.0.0.1:31487/ npm test` 通过 10 组，`python3 tools/test-preview.py` 通过 6 项。含手机和桌面、草稿、归档、导入导出、提醒、模拟网络与桥接、断网以及返回栈 |
| 离线单文件 | Chromium 直接打开 `release/bodao-offline.html`，导入虚构 34 楼串，定位 31 → 16 → 1 楼，浏览器返回依次还原到 16 → 31 楼 |
| 点击区 | 320×640 CSS px 时读串底栏依次为 45×44、44×44、85×44、44×44、54×44、44×44。360×760 首页第一张卡片的回复、订阅、归档分别为 84×44、44×44、46×44 |

## 安卓原生 UI 范围

用本机临时 JUnit 4 测试夹具运行 Robolectric 4.17，Android 16 API 36，720×1520 px。载入两次构建各自的 `app.jar` 和匹配的 APK 资源，分别执行 `java -Xmx320m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC … org.junit.runner.JUnitCore app.bodao.mobile.ReaderSmoke`。按真实视图调用 `performClick()`，用虚构内容检查以下结果。

- 选版 → 摄影 → 宠物，卡片回复直达对应串。归档再回逛岛保留 173 px 的列表位置。
- 186 楼偏移 34 px → 下一页 196 楼 → 上一页 186 楼偏移 34 px。点页码可选最新一楼，点楼层可选首楼。
- PO 筛选下定位非 PO 的 188 楼后，返回恢复 186 楼、27 px 偏移及 PO 筛选。两个不同引用的草稿分别保存，重新编辑第一份仍有原文。
- 本机只存 206 楼时跳到未保存的 218 楼会提示缺页，保留 186 楼进度。切回原来源恢复列表。
- 并存包额外检查通知 PendingIntent 和 JobScheduler，目标均属于 `app.bodao.mobile.preview`，类名分别为 `app.bodao.mobile.MainActivity` 和 `app.bodao.mobile.UpdateJob`。

本轮未在实体手机或完整 AVD 上验证新版的安装、同装、系统手势、键盘和实际通知投递。宿主无 KVM，软件模拟器中断。未用真实账号或发布内容。仓库已有的 Android 10–17 记录和 `android/screenshots` 均属于原预发布版，不能作为本轮证据。设备回归入口为 `android/tests/DeviceSmoke.java`，仅在全新隔离模拟器按 README 运行。