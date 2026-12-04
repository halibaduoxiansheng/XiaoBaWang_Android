# 小霸王游戏厅（XiaoBaWang）

一个完全离线的 FC / NES 游戏合集 Android App。内置 **479 款**经过实测可运行的经典游戏，打开就能玩，不需要联网、不需要登录；也支持自行导入 `.nes` ROM。

> ⚠️ **本项目仅供个人学习、怀旧与技术交流使用，禁止商用。** 内置 ROM 的版权归各原权利人所有，下载及使用者需自行承担相关法律责任。详见 [版权与免责声明](#版权与免责声明) 与 [LICENSE](LICENSE)。

---

## 功能特性

### 游戏与列表

- 内置 **479 个** FC/NES 游戏，约 149 MB，全部在真机/模拟环境实测可启动运行
- 分类浏览：全部、最近玩过、动作、射击、益智、体育、格斗、角色扮演、策略、其他、已导入
- 关键词搜索游戏名
- 右侧滑动指示器（滑轮），长列表快速定位
- 「最近玩过」分类：**玩过多少个就显示多少个，不设上限**，按最近时间倒序排列；长按卡片可移除单条记录
- 通过系统文件选择器导入自己的 `.nes` ROM，自动校验 iNES 文件头与 Mapper

### 游戏内功能

- 虚拟手柄：十字方向键或单摇杆二选一（支持斜方向）、A / B、SELECT / START
- 按键震动：可在设置面板开关，按下瞬间短震动反馈
- 按钮位置自定义：主界面「手柄设置」里可直接拖动预览调整；游戏内也保留「调整按钮位置」入口
- 即时存档 / 读档：
  - 工具栏「存档」手动保存
  - 退出游戏、切到后台时自动静默存档
  - 再次进入游戏自动恢复上次进度
  - 可在设置中清除本游戏存档
- 暂停 / 继续、重启、声音开关、返回
- 游玩统计：标题栏统计入口，显示累计游玩时长、玩过的游戏数，以及**玩得最多的前 7 个游戏**及各自时长，进度条带动态增长动画

### 其他

- 横屏沉浸式全屏，4:3 画面居中
- 完全离线运行，不上传任何数据，无广告、无账号体系

## 内置游戏分类

| 分类 | 数量 |
|---|---:|
| 其他 | 179 |
| 动作 | 135 |
| 角色扮演 | 51 |
| 益智 | 45 |
| 射击 | 29 |
| 策略 | 17 |
| 体育 | 15 |
| 格斗 | 8 |
| **合计** | **479** |

> 「其他」中的游戏大多来自上游仓库但没有名称清单，因此显示为 `ROM 编号`，功能不受影响。

## 安装

方式一：从本仓库 [Releases](../../releases) 页面下载 `app-debug.apk`，传到手机后点击安装。首次安装需要在系统设置中允许「安装未知来源应用」。

方式二：电脑连接手机后使用 ADB：

```bash
adb install -r app-debug.apk
```

> 小米 / HyperOS 等设备可能拦截 `adb install`（报 `INSTALL_FAILED_USER_RESTRICTED`）。遇到时可执行：
> ```bash
> adb push app-debug.apk /sdcard/Download/xiaobawang.apk
> adb shell am start -a android.intent.action.VIEW -d file:///sdcard/Download/xiaobawang.apk -t application/vnd.android.package-archive
> ```
> 然后在手机弹出的系统安装界面中手动确认。

## 使用说明

1. 打开 App，在顶部搜索框输入游戏名，或用分类标签筛选。
2. 点右上角齿轮进入「手柄设置」：可切换四按钮 / 摇杆、开关按键震动、拖动预览里的方块调整手柄位置，设置会保存并在下次进游戏时生效。
3. 点击游戏卡片进入游戏，横屏后等待 ROM 加载完成。
4. 左侧方向键 / 摇杆移动，右侧 A / B 操作，中间 SELECT / START 用于开始游戏。
5. 顶部工具条从左至右：暂停、重启、存档、声音、设置、返回；点一下画面即可唤出工具条，第一次点只负责显示，不会误触按钮。
6. 「最近玩过」分类里长按任意卡片，可以把该游戏从最近记录中移除（不影响游戏和存档）。
7. 游戏内「设置」可以开关按键震动、调整按钮位置、恢复默认布局、清除本游戏存档。
8. 返回列表后点击标题栏的统计图标，查看累计时长和前 7 名游戏排行。

## 构建

环境要求：JDK 17+、Android SDK（compileSdk 37 / minSdk 26）、Android Studio 或命令行工具。

```bash
./gradlew :app:assembleDebug
```

产物路径：`app/build/outputs/apk/debug/app-debug.apk`（约 167 MB，含全部 479 个 ROM）。

> 当前提供的是 **debug 签名** APK，方便直接安装和验证，不适合作为正式发行版本。

## 项目结构

```
app/src/main/
├── assets/
│   ├── emulator/               # JSNES 引擎 + 自写游戏页
│   │   ├── index.html
│   │   ├── app.js              # ROM 加载、渲染、虚拟手柄、存档、设置
│   │   ├── style.css
│   │   └── js/source/          # JSNES 核心（已做兼容性修复）
│   ├── roms/                   # 479 个 ROM（g001.nes ~ g479.nes）
│   └── games.json              # 游戏清单：id / 名称 / 分类 / mapper / 大小
├── java/com/harley/xiaobawang/
│   ├── MainActivity.kt         # 游戏列表页
│   ├── GameActivity.kt         # 游戏运行页、WebView Bridge、时长统计
│   ├── data/                   # 游戏、最近玩过、存档、时长等仓库
│   └── ui/                     # Compose 界面（列表、统计弹窗）
└── res/
```

## 技术实现

- **原生外壳**：Kotlin + Jetpack Compose（Material 3）
- **模拟内核**：JSNES（纯 JavaScript），通过 WebView 运行，无需 NDK / libretro
- **本地资源加载**：`WebViewAssetLoader` 把 assets 映射为 `https://appassets.androidplatform.net/`，规避 `file://` 下 fetch ROM 的限制
- **模拟器与原生通信**：JavaScript Bridge，存档经 gzip 压缩后写入 App 私有目录 `filesDir/saves/`
- **轻量数据持久化**：SharedPreferences 保存最近玩过记录、按键震动设置、游玩时长

### 已修复的引擎问题

在 JSNES 原始代码基础上做了以下修复：

1. `ppu.js`：NameTable 的 `tile` / `attrib` 数组未初始化，读取未写入的显存位置会崩溃
2. `mappers.js`：MMC3 的 `$C000` / `$C001` 两个 IRQ 寄存器语义写反，导致时序敏感游戏跑飞
3. `mappers.js`：Mapper 1 / 4 的 `fromJSON` 误用 `apply(this, s)`，改为 `call(this, s)`，使存档能正常恢复
4. `nes.js`：增加单帧死循环保护，异常 ROM 不会卡死整个页面
5. Android WebView 触摸输入：全局 `touch-action: none`，以 touch 事件为主、pointer 兜底，配合自动释放超时，解决虚拟按键按下无反应的问题

## 已知限制

- JSNES 仅支持 Mapper **0 / 1 / 2 / 3 / 4 / 5 / 7 / 11 / 34 / 66**，导入其他 Mapper 的 ROM 会被拒绝
- 少数 ROM 在此内核上仍可能运行异常；「忍者神龟3」因 CPU 跑飞已从上架清单中移除
- 存档是整份模拟器状态快照，不是标准电池存档（SRAM），不同版本模拟器之间不通用
- 游玩统计和最近玩过记录保存在本机，卸载 App 后会清空
- 无联网功能；`INTERNET` 权限仅用于 WebView 本地资源加载机制

## 版权与免责声明

1. 本项目内置的 ROM 是经典 FC 游戏卡带镜像，**著作权、商标权及其他相关权利归各自原权利人所有**，本项目不主张也不拥有这些权利。
2. 本项目仅提供模拟器框架的技术实现与个人怀旧场景下的使用方式，**不得用于任何商业目的**，包括但不限于：出售 App 或 APK、捆绑广告、收费分发、直播/视频引流获利、二次打包商用等。
3. **下载者、安装者和使用者需自行判断并承担使用本软件及内置 ROM 所产生的全部法律责任与风险**，包括但不限于版权侵权责任。作者不承担任何直接或间接责任。
4. 如相关权利人认为本项目内容侵犯其合法权益，请立即停止使用并删除相关文件。
5. 本项目代码中由本项目编写的部分采用自定义非商用授权，详见 [LICENSE](LICENSE)；内置的 JSNES 模拟器源码遵循 **GPLv3**，详见 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)。

## 第三方组件

| 组件 | 许可 | 说明 |
|---|---|---|
| JSNES（Ben Firshman） | GPL v3 或更新版本 | NES 模拟核心，源码中已做兼容性修改 |
| AndroidX WebKit / Jetpack Compose | Apache 2.0 | 官方 Android 依赖库 |

---

本项目由个人出于学习与怀旧目的维护，**请勿商用**。
