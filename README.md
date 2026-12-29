# 泊岛

## 本地交互试用版

此分支沿用上游 0.1.0 的版本号。下文的预发布链接、兼容性表、截图和签名摘要均属于原版。新构建请以实际 APK 和相应的设备测试日志为准。

- 首页点底栏「选版」或右上版块网格，直接进入指定版块。顶部保留横滑版块栏。选版或去归档再回来，列表保持原位置。点卡片读串，长按打开菜单，点回复数直接写回复。
- 阅读页点楼层或页码打开相应的数字输入。试从 186 楼往下滑一点，翻到下一页再回来。应恢复 186 楼和滑动偏移。点 187 楼的引用可预览，定位后用返回键或「回到 186 楼」回到原位置。
- 参考[霞岛交互引导](https://github.com/orzogc/xdnmb/blob/2467f43/lib/app/widgets/guide.dart)的选版、点页码和长按操作，以及[引用预览](https://github.com/orzogc/xdnmb/blob/2467f43/lib/app/widgets/reference.dart)。楼层和页码独立，保留原有跨源续读、离线归档和书签。
- 按下文准备依赖后，执行 `PREVIEW=yes npm run build:android` 生成 `release/Bodao-Preview.apk`（泊岛试用，`app.bodao.mobile.preview`），可与旧版并存，数据和账号独立。`npm run build:android` 仍生成原包名。自行签名无法覆盖旧版，请勿为了试用而卸载旧版。
- 对隔离的全新离线模拟器设置 `ANDROID_SERIAL`，先运行 `PREVIEW=yes bash tools/device-test.sh`，再运行 `PREVIEW=yes bash tools/check-device.sh`。并存包的记录单独写入 `build/preview-results/`。默认包的验证方式见下文。

**Android 10 及以上的匿名版客户端**　·　0.1.0 测试版　·　[AGPL-3.0](LICENSE)

在线逛版和本机归档共用楼层进度。地铁里断网，打开已保存的一页就能接着看。恢复联网后，补齐缺页和新回复。支持文字发串、回复、长串阅读、按串提醒，以及 [nmb-reader](https://github.com/K-02-b/nmb-reader) 和 [nmb-exporter](https://github.com/K-02-b/nmb-exporter) 的单串 JSON。

<p align="center">
  <img src="android/screenshots/home.png" width="30%" alt="泊岛的体验区首页和继续阅读入口">
  <img src="android/screenshots/reader.png" width="30%" alt="离线继续阅读第 186 楼">
  <img src="android/screenshots/reminders.png" width="30%" alt="自定义检查间隔、订阅范围和 Android 通知渠道">
</p>

[下载 Android 预发布版](https://github.com/K-02-b/bodao/releases/tag/v0.1.0-preview.1) · [快速试用](#从第-186-楼开始) · [饼干与登录](#饼干登录和发言) · [消息提醒](#消息提醒) · [兼容性](#android-兼容性) · [构建与测试](#在本机构建)

原生 Android 应用位于 [android/](android/)。网页原型位于 [src/](src/)，只读服务由 [server.py](server.py) 提供。两者的数据分别保存在本机。本项目与原站及参考客户端无隶属关系。

| 文件 | 用途 |
| --- | --- |
| [Bodao-Android.apk](https://github.com/K-02-b/bodao/raw/refs/tags/v0.1.0-preview.1/downloads/Bodao-Android.apk) | 安装原生测试版，包名为 `app.bodao.mobile` |
| [design.html](https://github.com/K-02-b/bodao/blob/v0.1.0-preview.1/downloads/design.html) | 查看 11 个网页交互界面、10 张安卓实测截图和各系统验证记录 |
| [bodao-offline.html](https://github.com/K-02-b/bodao/blob/v0.1.0-preview.1/downloads/bodao-offline.html) | 在浏览器离线试用虚构内容和本机文件功能 |
| [bodao-source.zip](https://github.com/K-02-b/bodao/raw/refs/tags/v0.1.0-preview.1/downloads/bodao-source.zip) | 源码、构建说明、测试和两份 HTML |

查看 HTML 时，点 GitHub 文件页的下载按钮，保存到本机后用浏览器打开。也可以在预发布页下载 **Assets → Source code (zip)**，解压后打开 [downloads/](https://github.com/K-02-b/bodao/tree/v0.1.0-preview.1/downloads)。该目录仅随预发布标签提供。从 `main` 克隆后可按下方说明自行构建。

## 先在 Android 10 及以上设备试用

在 [v0.1.0-preview.1](https://github.com/K-02-b/bodao/releases/tag/v0.1.0-preview.1) 中下载 [Bodao-Android.apk](https://github.com/K-02-b/bodao/raw/refs/tags/v0.1.0-preview.1/downloads/Bodao-Android.apk)。可用 `sha256sum Bodao-Android.apk` 和同一版本的 [SHA256SUMS.txt](https://github.com/K-02-b/bodao/raw/refs/tags/v0.1.0-preview.1/downloads/SHA256SUMS.txt) 核对文件完整性。签名证书的名称为 `K-02-b`，仅用于这一测试版。首次体验不需要账号、饼干或通知权限。

如果只想验证通知，打开「我的 → 消息提醒 → Android 系统通知」，允许通知后点「发送本机测试通知」。这一步不需要订阅，也不会访问原站。若系统未显示，先确认应用通知和「订阅更新渠道」均已打开。测试通知能显示但某条串没有提醒时，检查是否打开自动检查、当前范围是否包含该串，以及是否处于离线阅读模式。查新只处理真实串，首次建立查新进度可能不会收到历史提醒。

## 从第 186 楼开始

1. 首次打开进入体验区。点「继续阅读」打开《在海边开一家旧书店》，点第 186 楼右侧的书签，给它换一个名字。
2. 点读串页的来源按钮，选择本机副本或离线阅读。示例的 218 楼中有 206 楼已保存。打开书签仍会回到第 186 楼。恢复联网后，可以在归档中补齐 12 楼。
3. 点逛岛左上角的「体验区」切换到「X 岛在线」。初次使用为匿名浏览。可选 10 个常用版块，也可按串号打开。示例内容均为虚构，体验区试发仅在本机可见。
4. 点星标订阅，点归档保存已加载页或整串。归档后的串会在打开新页时保存已读页。增量归档会核对末页并补齐缺页。保持应用打开，任务可暂停，恢复时复用已经完成的页。
5. 在「归档」里查找已存正文、发言 ID、串号、楼号、标签和书签。长串按页展示，可只看 PO、预览已载入的引用、复制正文、调整字号和行距。手机端搜索范围限本机已载入或归档的文字。

## 饼干、登录和发言

进入「我的 → 饼干管理」添加本人持有的饼干。可保存多枚，启用其中一枚，也可以随时切回匿名。

- **手动导入**支持原值、含 `userhash` 的 Cookie 字段和导出 JSON，保存时只提取目标值。
- **从二维码图片导入**使用系统文件选择器。图片上限为 12 MiB，二维码由本机解码。
- **登录获取饼干**通过 HTTPS 直连 `www.nmbxd1.com`。用户输入邮箱、密码并自行填写图形验证码，按编号选取账号已有的一枚饼干，确认后才保存。临时会话在取消或选择后结束，密码不写入磁盘。
- 饼干和备注用 AES-256-GCM 加密，密钥由 Android Keystore 管理。匿名浏览不附加发言饼干。移除操作只影响本机。卸载、清除数据或更换签名后，需要再次导入。
- **发串和回复**支持文字、引用和本机草稿。真实发言显示目标版块或串号、内容和所选饼干备注，确认后提交。失败或结果未知时保留草稿，请先在原站核对，客户端不会自动重发。
- 当前在线版以文字为主。原站图片、附件及原站要求的额外验证需到原站处理。接口、验证码及发言权限可能随原站调整。开发测试没有使用真实账号密码、订阅 ID 或发布真实内容。

## 消息提醒

进入「我的 → 消息提醒」，也可以从「追更」右上角进入。自动检查默认关闭，间隔默认为 30 分钟。关闭自动检查后仍可「立即检查」。

| 检查全部订阅 | 检查对象 | 与另一份名单的关系 |
| --- | --- | --- |
| 开启，默认 | 本机完整的 X 岛订阅，包括星标与用户导入的串 | 不读单独名单 |
| 关闭 | 仅检查单独勾选或通过串号加入的真实串 | 不影响订阅，空名单暂停查新 |

例如订阅有 A、B、C，名单有 B、D，开关开启检查 A、B、C，关闭检查 B、D。D 可以不订阅。两份名单都持久保存，同一串共用查新进度。体验区示例和未接回原串的导入副本不会发起提醒请求。

- 「追更 → 导入 X 岛订阅」允许用本人的订阅 ID 逐页读取、按串号去重并合并到本机。仅本次使用 ID。原站后续变动需要重新导入，合并不会自动取消本机已有订阅。
- 前台可自定义 **1 至 1440 分钟**。Android 持久化 JobScheduler 周期的系统下限为 15 分钟。填 7 分钟时后台按 15 分钟注册，填 47 分钟时按 47 分钟注册。需要网络，系统休眠、强行停止、配额或厂商省电策略会影响实际运行时间。
- 每次按串检查，单轮预算约 3 分钟，每串先请求首页，再处理最多 4 页新增数据。大列表按游标续查。未达提醒条件的变化累计计算。没有可靠起点时先建立基线，避免把历史全部推成新消息。
- 新回复数、PO 新回复数和新增正文字数满足任一已启用条件即提醒。填 0 关闭单项。只等楼主时，PO 一项填 1，另两项填 0。
- 已注册 **订阅更新** 和 **PO 更新** 两条系统通知渠道，分别设置声音和振动。包含 PO 更新的通知走 PO 渠道。Android 13 起需授权系统通知。拒绝权限仍可看应用内消息。「发送本机测试通知」无需访问原站。
- 同一串合并未读，最多保存 250 条真实串消息记录。点消息按第一条未读帖的编号定位。缺页时不假装读过，新回复不会被较旧的已读回执覆盖。锁屏公开内容隐藏正文和身份。

## 本机数据

Android 使用原生控件、SQLite 和系统文件选择器。网页使用 React 和 IndexedDB。两者各自保存本机数据，不会跨设备同步。网页在线预览只通过本项目的只读服务访问公开文字，不接收真实饼干、密码或订阅 ID。离线 HTML 只含体验区及本机文件功能。浏览器若禁用本机存储，关闭页面前请及时导出。

- 手机端按串管理归档。未验证在手机上直接装载两千万楼层的整库。
- 导入单串 JSON，Android 上限 32 MiB，网页上限 64 MiB。支持 nmb-reader 的 `thread/posts`、nmb-exporter 按页分组的对象和单串楼层数组。按原始帖子编号去重，导入副本与原站数据分开保存。
- 选择「接回 X 岛原串」时先核对串首，再尝试按原始帖子编号继续阅读。保留独立导入副本。缺少串首、权限不足或楼层已变化时可能无法精确匹配。
- 可导出已载入内容或本机副本，支持 JSON、Markdown 和 TXT，也可选择仅 PO。JSON 中 `cookie` 指原帖公开显示的发言 ID。导出文件不写入密钥库、密码或登录饼干。归档导出是单串文字交换格式，不能恢复整套应用偏好、草稿和提醒。
- 归档、草稿和阅读进度保存在应用私有目录中。饼干另行加密。本机归档没有整库加密。迁移、卸载或清理数据前请先导出所需内容。

## Android 兼容性

支持目标为 Android 10 及以上。编译和目标 SDK 都为 37。清单保留了 API 26 的安装下限，Android 8、9 不在本次验证范围内。单份 APK 仅包含 DEX 和资源，不捆绑按处理器区分的本地库。

### 0.1.0 测试版实测

[14 轮完整记录](android/compatibility.json) 均来自同一份 APK，使用 AOSP x86_64 模拟器和虚构数据。每个版本都验证了续读、归档、文件、两条通知渠道、Keystore、提醒范围和系统返回。Android 13 起分别检查允许和拒绝通知权限的情况。

| Android | API | 系统通知可用 | 拒绝通知权限 |
| --- | --- | --- | --- |
| 10 | 29 | 60/60 | 无需申请 |
| 11 | 30 | 60/60 | 无需申请 |
| 12 | 31 | 60/60 | 无需申请 |
| 12L | 32 | 60/60 | 无需申请 |
| 13 | 33 | 60/60 | 56/56 |
| 14 | 34 | 60/60 | 56/56 |
| 15 | 35 | 60/60 | 56/56 |
| 16 | 36 | 60/60 | 56/56 |
| 17 | 37 | 60/60 | 56/56 |

本轮 APK 的 SHA-256 为 `247045e5281e42d2bea9fa3f107ebe98f4d73cebaa411d5ef34d61a1304e77bb`。自行构建使用本机的签名，校验值会不同。Android 13、14、15 部分轮次有模拟器系统弹窗，恢复后补按系统返回键，程序核对了返回后的页面。

### 平台适配

- Android 10 使用旧版系统栏和返回键处理，Android 11 起通过 WindowInsets 为系统栏、键盘和屏幕缺口留出空间。
- Android 13 起通过 OnBackInvokedDispatcher 响应系统返回，并按需申请通知授权。旧版系统无需申请该运行时权限。
- 采用系统文件选择器打开二维码和归档，使用系统的创建文档流程导出，无需直接访问共享存储。没有申请相机或全部文件访问权限。
- `design.html` 的「兼容性实测」提供按系统版本和权限状态选择的中文明细。JSON 中 `forcedActivityRecreation=true` 表示额外验证主界面重建，`repeatedSystemBackAfterDialog` 记录系统弹窗消失后补按返回键的情况。
- 未覆盖所有厂商系统、长期待机、真机网络和未来系统版本。系统渠道和后台任务注册成功并不保证每一轮准点执行。

## 在本机构建

推荐 Linux x86_64、Node.js 20 及以上、Python 3.11 及以上、OpenJDK 21、zip、unzip、OpenSSL 和 Chromium。使用系统原有的 Android SDK 许可条件。请先确认适用的 [Android SDK 条款](https://developer.android.com/studio/terms)。

### 网页原型

```bash
npm ci
python3 -m venv .venv
source .venv/bin/activate
python3 -m pip install -r requirements.txt
npm run build
python3 server.py --port 3000
```

访问 `http://127.0.0.1:3000/`。默认只监听本机，提供 `release/` 静态内容和受限于固定原站的两个匿名公开只读接口。原站请求间隔至少 2.5 秒，短时缓存公开文字，遇到限流退避。服务不会转发浏览器 Cookie。网页查新需要页面保持可见。

### Android 原生应用

```bash
npm ci
python3 tools/fetch-sdk.py
npm run test:native
npm run build:android
sdk/android-15/apksigner verify --verbose --print-certs release/Bodao-Android.apk
```

- `fetch-sdk.py` 从 Google 和 Maven Central 下载固定版本的 Linux 构建工具、Android 17 平台、ECJ、jsoup、ZXing 和测试依赖，逐项核对 SHA-256。`sdk/android-15` 是构建工具目录，编译平台位于 `sdk/android-37.0`。
- `tools/android.sh` 使用 aapt2、ECJ、D8、zipalign 和 apksigner 组装原生 APK。Node 用于生成虚构示例数据。PNG 图标随源码提供，可选的图标再生成脚本还需要 `sharp`。
- 首次构建会在 `sdk/` 内创建本机测试密钥，后续在同一目录构建沿用该密钥。密钥与口令不在源码包内。自建 APK 签名不同，无法覆盖安装下载的测试版。需要卸载前先备份数据。正式分发前应改用自行妥善管理的正式签名。

### 验证和打包

```bash
# 保持前面的网页服务运行，在另一终端执行
export CHROMIUM=/usr/bin/chromium
npm test
python3 tools/test-preview.py
npm run design
npm run test:design
npm run bundle
(cd release && sha256sum -c SHA256SUMS.txt)
```

`python3 tools/test-preview.py` 用虚构页面检查匿名读取、空响应、限流和重复页。`npm test` 包含浏览器尺寸、归档、断网、导入、导出、提醒状态及模拟设备接口测试。安卓端独立运行原生代码，设备行为请用下面的测试验证。`node tools/public-smoke.mjs` 是可选的在线只读测试，会匿名访问一个公开版块和其中一条串，避免在频繁循环中调用。

```bash
# 先构建 Android 应用，再准备全新、无私人资料的离线模拟器
bash tools/device-test.sh
export ANDROID_SERIAL=emulator-5554
# Android 13 起依次验证已授权、未授权两种情况，较早系统只跑一次
NOTIFICATIONS=both bash tools/check-device.sh
# 跑完所选系统后，汇总本次安装包的检查记录，并更新设计说明
python3 tools/collect-results.py
npm run design
```

测试用 APK 仅用于隔离模拟器。脚本会安装应用和同签名测试包、调整指定模拟器的通知权限，并写入虚构数据。不要在日常设备上运行。测试会验证平台返回键、系统通知渠道、密钥库、查新范围、调度、首条未读、阅读位置、草稿和单串文件。可用 `NOTIFICATIONS=grant` 或 `NOTIFICATIONS=deny` 单独验证一种通知权限状态。另外可以传入 `RECREATE=yes`，在进入读串和消息设置前先要求系统重建主界面，确认新的数据库连接能正常使用。可选 `GALLERY=yes` 会在模拟器内截取演示界面，保存到 `build/results/`。在软件模拟器上，系统截图接口可能暂时不可用。此时可用 `GALLERY=no` 跑完整功能验证，单独执行 `adb exec-out screencap -p > build/screen.png` 检查虚构界面。站点和登录数据的解析使用合成样本。

输出包括 `release/Bodao-Android.apk`、`release/design.html`、`release/bodao-offline.html`、`release/bodao-source.zip`、`release/android-checks.json`、`release/LICENSE`、`release/NOTICE.txt` 和 `release/SHA256SUMS.txt`。应用数据、测试密钥、SDK 和 QA 安装包均不在源码包内。

## 代码分布与参考

| 路径 | 用途 |
| --- | --- |
| `android/src/app/bodao/mobile/MainActivity.java`、`Kit.java` | 页面导航、系统栏、网络切换和前台计时 |
| `Catalog.java`、`BookView.java`、`Compose.java`、`Options.java` | 逛岛、阅读、发言、归档、订阅和设置 |
| `Library.java`、`ArticleFile.java` | SQLite 归档、楼层进度和单串文件 |
| `Island.java`、`IslandData.java`、`AccountDialogs.java`、`Vault.java` | HTTPS、原站格式解析、账号输入和密钥库 |
| `Watch.java`、`Alerts.java`、`UpdateJob.java` | 查新进度、阈值合并、通知渠道和后台任务 |
| `android/tests/` | 原生规则测试和模拟器界面测试 |
| `src/`、`public/`、`server.py` | 独立网页原型、示例素材和匿名公开阅读服务 |

- [霞岛](https://github.com/orzogc/xdnmb) 与 [xdnmb_api](https://github.com/orzogc/xdnmb_api) 提供登录获取饼干、订阅、续读以及原站请求格式参考。
- [黎明岛](https://github.com/MisoraRin/DawnIsland) 与 [DawnIslandK](https://github.com/yudanhezhongweijie/DawnIslandK) 提供消息记录和引用交互参考。
- [蓝岛](https://landao.app/) 参考公开产品介绍和阅读体验。
- [nmb-reader](https://github.com/K-02-b/nmb-reader) 和 [nmb-exporter](https://github.com/K-02-b/nmb-exporter) 用于核对归档格式与阅读需求。
- 第三方许可及演示区图片来源见 [public/NOTICE.txt](public/NOTICE.txt)。

## 许可证

Copyright © 2026 [K-02-b](https://github.com/K-02-b)

泊岛的项目代码按 [GNU Affero General Public License 第 3 版](LICENSE) 发布。第三方库、图标和演示图片保留各自的许可条件。分发安装包或提供修改后的网络服务时，请同时按许可证要求提供对应源代码。
