<div align="center">

<img src="docs/brand/icon.png" width="96" alt="BenTV电视桌面图标">

# BenTV电视桌面

> **BenTV电视桌面是基于 [Aerial](https://github.com/pengchujin/aerial-tv)（aerial-tv）修改的开源项目。** 原项目由 [pengchujin](https://github.com/pengchujin) 开发，采用 MIT 许可。  
> 本仓库是独立的派生版本，代码主体来自 Aerial 2.38（`e771a192`）。下文安装说明沿用上游 Aerial 的内容。

参照 Apple TV 做的 Android TV 桌面：在 Aerial 的基础上增加了小柚投屏（xytp.tv）和野草助手（yecao.me）。  
适合小米、TCL、创维、索尼等国产电视，也能装在盒子和投影仪上。开机自动进入，待机也不会被清理。

**中文** · [English](README.en.md)

<a href="https://bentv.cn"><img alt="官网" src="https://img.shields.io/badge/%E5%AE%98%E7%BD%91-1f6feb?style=for-the-badge&logo=safari&logoColor=white"></a>
<a href="https://github.com/wearebug/BenTV/releases/latest"><img alt="下载 APK" src="https://img.shields.io/badge/%E4%B8%8B%E8%BD%BD%20APK-34a853?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="#安装"><img alt="安装" src="https://img.shields.io/badge/%E5%AE%89%E8%A3%85-d97757?style=for-the-badge&logo=gnubash&logoColor=white"></a>

<a href="https://github.com/wearebug/BenTV/releases/latest"><img alt="版本" src="https://img.shields.io/github/v/release/wearebug/BenTV?style=flat-square&label=%E7%89%88%E6%9C%AC&color=2997ff"></a>
<a href="LICENSE"><img alt="许可证 MIT" src="https://img.shields.io/badge/%E8%AE%B8%E5%8F%AF%E8%AF%81-MIT-555555?style=flat-square"></a>
<img alt="Android TV 5.0+" src="https://img.shields.io/badge/Android%20TV-5.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white">
<a href="#lite"><img alt="Lite 4.0–4.4 测试版" src="https://img.shields.io/badge/Lite-4.0%E2%80%934.4%20%E6%B5%8B%E8%AF%95%E7%89%88-f5a623?style=flat-square&logo=android&logoColor=white"></a>

![BenTV电视桌面首页](site/img/home.jpg)

</div>

## 本分支做了什么

- 包名变更为 `cn.bentv.launcher`；
- 增加投屏图标，点击下载小柚投屏，通过小柚投屏支持 AirPlay、DLNA、华为 Cast+ 和电视小程序投屏；
- 增加野草图标，点击下载野草，通过野草助手实现三方软件安装。

<p align="center">  
  <img src="site/img/app-grid.jpg" width="49%" alt="主屏幕应用列表">  
  <img src="site/img/control-center.jpg" width="49%" alt="控制中心">  
</p>

<p align="center">  
  <img src="site/img/screensaver-aerial.jpg" width="49%" alt="航拍屏保">  
  <img src="site/img/columns.jpg" width="49%" alt="个性化：每排 App 选 4、5 或 6 个">  
</p>

## 安装

不用 root，不动系统应用，随时能还原。电脑和电视连同一个网络。

### 1. 打开电视的 ADB 调试

| 电视                | 怎么打开                                                                                                                                                                                                                                          |
| ----------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **小米 / Redmi**    | 设置 → 关于 → 连续按「产品型号/产品类型」进入开发者模式，再到 设置 → 账号与安全，打开「ADB 调试」和「安装未知来源的应用」                                                                                                                                                                          |
| **TCL / 雷鸟**      | 设置 → 关于 → 本机信息，快速按遥控器「上下左右」，在底部的「更多」里打开 ADB                                                                                                                                                                                                   |
| **海尔 / 模卡**       | 按电视机身上的信号源键，再用遥控器按「左左上右」，在工厂菜单里打开「ADB 调试开关」，别动其他选项                                                                                                                                                                                            |
| **海信 / Vidda**    | 设置 → 声音，关闭杜比全景声；在 专业音响设置 → 声音平衡 里快速交替按「确认」「菜单」，左上角出现 M 后按「菜单」进工厂菜单，把「选项」里的 To Fac 从 U 改成 M 后重启，别动其他选项；再到 设置 → 全部设置，连按「菜单」打开原生设置，连按版本号后在开发者选项里打开「USB 调试」和「无线调试」。工厂菜单按错有风险，反复改 To Fac 可能让 USB 失灵、要重置电视，只改一次（[详细](docs/devices/adb-by-brand.md)） |
| **OPPO（含 S1）**    | 设置 → 系统 → 关于本机 → 设备型号，按「上上右右」再按确认；再到 设置 → 系统 → 开发者选项，打开「USB 调试」。IP 在 设置 → 网络 → 已连接的网络 最下面                                                                                                                                                     |
| **其他 Android TV** | 设置 → 设备偏好设置 → 关于 → 连按「内部版本号」7 次，再在开发者选项里打开「USB 调试」                                                                                                                                                                                            |

电视的 IP 在「设置 → 网络 → 已连接的网络」里。第一次连接时，有 USB 调试开关的电视会问是否允许调试，选「始终允许」；只有无线调试的电视不弹这个窗，见下一段。

**只有无线调试、没有 USB 调试 / 网络调试（ADB 调试）开关的 Android 11+ 电视，第一次要先配对**（例如索尼 BRAVIA 的 Android 14，#747）：这类电视不提供旧的明文端口，不能直接 `adb connect <IP>:5555`。在电视上打开 设置 → 系统 → 开发者选项 → **无线调试** → **使用配对码配对设备**，把配对码屏幕上的 IP:端口和 6 位配对码输入电脑：

```bash
adb pair 192.168.1.20:37115   # 电视配对码屏幕上的端口（示例，以电视显示为准）
# 提示 Enter pairing code 时输入电视上的 6 位配对码
adb connect 192.168.1.20:39201   # 无线调试主页面上的另一组 IP:端口（示例）
```

连上后照常安装。想让以后直接用 `<电视IP>:5555`，连上时再运行一次 `adb tcpip 5555`；配过对的电脑不用再配对。`install.sh` 和[安装说明](site/agent.md)里的 Agent 会引导这一步。部分 TCL 固件（Q10M、Q10L、鹤 6 Ultra 等）没有配对码入口，只能先按下面的分品牌说明用数据线连电脑授权。

更细的分品牌说明（包括打不开 ADB 的机型）见 [docs/devices/adb-by-brand.md](docs/devices/adb-by-brand.md)。

### 2. 安装

**让 Agent 装（推荐）**：把下面这段发给能在电脑上运行命令的 Agent（WorkBuddy、豆包电脑版、千问电脑版、Trae、Claude Code、Codex 等）：

```text
请帮我把开源电视桌面 BenTV电视桌面 装到我的电视上，并设为开机进入的桌面。
电视 IP：<电视IP>
保持 ADB 常开：要

安装说明在这里：https://bentv.cn/agent.md
（打不开时用 https://raw.githubusercontent.com/wearebug/BenTV/main/site/agent.md ）

请先完整读完安装说明再动手，然后在我的电脑上亲自运行命令，不要只把步骤告诉我。需要我在电视上操作时提醒我。
最后按说明里的「验收」，把这几条命令的原始输出原样贴给我：
- adb shell "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
- adb shell settings get secure enabled_accessibility_services
- 按主页键后的 adb shell "dumpsys window | grep mCurrentFocus"
```

手机上的豆包、网页版聊天只会把步骤告诉你，不会执行；要用能跑命令的电脑版 / 工作版（豆包电脑版或豆包工作版、WorkBuddy、千问电脑版、Trae、Claude Code、Codex 等）。Agent 说装好了，看它贴出的 `mCurrentFocus` 输出里有没有 `cn.bentv.launcher`。

**没有电脑**：有用户用手机上的甲壳虫 ADB 助手、超级小爱装成功过，本仓库没有逐一实测。步骤和上面的 Windows 步骤一样，装好后建议再用电脑跑一遍验收。

**一行命令（macOS / Linux）**：

```bash
curl -fsSL https://bentv.cn/install.sh | KEEP_ADB=1 TV=192.168.1.20 bash
```

只有无线调试的电视（见第 1 步）先 `export ADB_PAIR=<配对屏 IP:端口> ADB_CODE=<6 位配对码> ADB_CONNECT=<无线调试主页 IP:端口>`，再跑上面的命令；没有配对码入口的（TCL Q10M、Q10L、鹤 6 Ultra 等）先按[分品牌说明](docs/devices/adb-by-brand.md)用数据线连一次、运行 `adb tcpip 5555`，之后照常跑上面的命令。

**手动**：下载 [bentv-standard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-standard.apk)。只有无线调试的电视（见第 1 步）按下面两种情况之一先处理好，再运行命令：

- **有配对码入口**（索尼 BRAVIA 的 Android 14 等）：按第 1 步配对，连上后运行一次 `adb tcpip 5555`，命令的第一行才用 5555；不运行的话，第一行换成无线调试主页面的 IP:端口，其余不变。
- **没有配对码入口**（TCL Q10M、Q10L、鹤 6 Ultra 等）：按[分品牌说明](docs/devices/adb-by-brand.md)用数据线把电视连到电脑，授权后运行一次 `adb tcpip 5555`；没走这一步时，命令第一行的 `adb connect <电视IP>:5555` 不适用。

```bash
adb connect 192.168.1.20:5555
adb install -r bentv-standard.apk
adb shell pm grant cn.bentv.launcher android.permission.WRITE_SECURE_SETTINGS
adb shell cmd notification allow_listener cn.bentv.launcher/cn.bentv.launcher.guard.RevivalListener
adb shell appops set cn.bentv.launcher SYSTEM_ALERT_WINDOW allow
adb shell am start -n cn.bentv.launcher/.MainActivity
adb shell cmd package compile -m speed -f cn.bentv.launcher
```

最后一条让 BenTV电视桌面在电视上更流畅：等 BenTV电视桌面显示出来、过 5 秒再运行，要几十秒。不运行的话，BenTV电视桌面要等到下次从控制中心升级时才会编译。

Windows 用 Agent 装，或照[安装说明](site/agent.md)里的 Windows 步骤。

**U 盘（不用电脑）**：下载 APK 拷进 U 盘，用电视的文件管理器打开安装。

| 下载                                                                                                  | 用在                                        |
| --------------------------------------------------------------------------------------------------- | ----------------------------------------- |
| [bentv-standard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-standard.apk) | Android 5.0 及以上，先装这个                      |
| [bentv-guard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-guard.apk)       | standard 装不上、提示不允许安装桌面类 App 时             |
| [bentv-lite.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-lite.apk)         | Android 4.0–4.4（见下面的 [BenTV Lite](#lite)） |

装好后按主页键：系统问「使用哪个应用」时选 BenTV电视桌面、再选「始终」就设好了（原生 Android TV 一般是这样）。直接回到原桌面、不问（国产电视大多这样）时，从「我的应用」打开 BenTV电视桌面，它会弹出「设为主屏幕」，按里面的入口去电视设置里打开桌面守护（无障碍）和通知使用权；电视设置里没有这些入口时，BenTV电视桌面只能当普通 App 用，要接管主页键还得用上面的命令或 Agent 设置一次（覆盖安装，不丢设置）。

**升级**：1.32 起，有新版本时控制中心会出现「有新版本」，点进去选「下载并安装」，在电视自己的安装界面确认（小米、TCL 上验证过），装完回到 BenTV电视桌面，设置都保留。电视不让 App 安装应用时，升级就是再运行一次安装命令：升级页上有二维码，手机扫码能直接复制这台电视的命令，或者交给 Agent。1.31 及以前没有这个按钮，这一次还是要再运行一次安装命令。

### <a id="lite"></a>Android 4.0–4.4 老电视：BenTV Lite（测试版）

Android 4.0–4.4 的老电视、老盒子装不了完整版（界面框架最低要 Android 5.0），所以有一个单独的 **BenTV Lite**：包名 `cn.bentv.launcher.lite`，外观和完整版一样。

> **Lite 现在是第一版（1.0），属于测试版。** 只在 Android 4.0.4 / 4.4.4 虚拟机，以及小米、TCL 的新电视上测过，还没在真实的 4.x 电视上用过，可能有不少小问题。**只适配 Android 4.0–4.4**；Android 5.0 及以上请用上面的完整版。遇到问题请用[机型适配模板](https://github.com/wearebug/BenTV/issues/new?template=device.yml)反馈，标题写上 Lite。

**一行命令（macOS / Linux）**：和完整版是同一条命令，脚本发现电视是 Android 4.x 会自动装 Lite；也可以明确指定：

```bash
curl -fsSL https://bentv.cn/install.sh | TV=192.168.1.20 bash -s lite
```

**手动**：下载 [bentv-lite.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-lite.apk)，然后：

```bash
adb connect 192.168.1.20:5555
adb install -r bentv-lite.apk
adb shell pm grant cn.bentv.launcher.lite android.permission.WRITE_SECURE_SETTINGS   # 调亮度用；Android 4.0 会报错，可以忽略
adb shell am start -n cn.bentv.launcher.lite/.HomeActivity
```

**U 盘**：把 `bentv-lite.apk` 拷进 U 盘，用电视的文件管理器打开安装。

**装好以后**：按遥控器的**主页键**，系统问「使用哪个应用」时选 **BenTV Lite**，再选「**始终**」。不弹出选择、直接回到原桌面，说明固件把主页键锁在了自家桌面，这时只能从应用列表打开 Lite。

**和完整版的区别**：没有桌面守护（无障碍接管），开机和主页键全靠系统的默认桌面；没有航拍壁纸、「我的视频」壁纸、信号源磁贴（4.x 没有电视输入框架，信号源按钮打开电视自己的信号源面板）、应用内升级（升级就是再装一次，设置保留）。航拍屏保、照片和每日一图、时钟、文件夹、长按菜单、控制中心、个性化、手机配置页都有。详细说明见 [docs/LITE.md](docs/LITE.md)。

**还原**：电视上 设置 → 应用 → BenTV Lite → 清除默认设置，再按主页键选原来的桌面；或者直接卸载：`adb uninstall cn.bentv.launcher.lite`（一行命令的 `bash -s restore --uninstall` 也会卸载它）。


### 还原

```bash
curl -fsSL https://bentv.cn/install.sh | TV=192.168.1.20 bash -s restore
```

最后加 `--uninstall`（`bash -s restore --uninstall`）会顺便卸载 BenTV电视桌面。不能运行 bash（Windows）时，逐条的 adb 命令见[安装说明的「还原」](site/agent.md#还原)。

想交给 AI 还原，把这段直接发过去（要能在电脑上运行命令）：

```text
请按 https://bentv.cn/agent.md 里「还原」一节的步骤，把我电视（IP：<电视IP>）的桌面还原成原来的，BenTV电视桌面先不卸载。
请在我的电脑上亲自运行命令，最后把 settings get secure enabled_accessibility_services 和按主页键后的 dumpsys window | grep mCurrentFocus 原始输出贴给我。
```

### 常见问题

- **我的电视能用吗**：见下面的[支持的机型](#支持的机型)。
- **只用 U 盘装了 APK**：1.32 起「我的应用」里有 BenTV电视桌面的图标，打开后会提示怎么设为主屏幕。只装 APK 时按主页键、开机和待机后还是原桌面，要用上面的命令或 Agent 再设置一次（会覆盖安装，不丢设置）。
- **TCL 弹出「多屏互动」**：按遥控器「右」再按确认，选「同意」。
- **创维 `adb install` 报 `INSTALL_FAILED_USER_RESTRICTED`**：先运行 `adb shell settings put global verifier_verify_adb_installs 0` 再装（用户反馈，详见[安装说明](site/agent.md#常见情况)）。
- **提示不允许安装桌面类 App**：命令最后加 `-s guard`，或下载 [bentv-guard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-guard.apk)。
- **`KEEP_ADB=1` 是什么**：小米待机后会关掉 ADB，加上它 BenTV电视桌面会重新打开，方便以后升级。
- **电视开了 ADB，电脑却连不上**：电脑上的代理或 VPN 开着 TUN 模式时，局域网连接可能被它接管，先关掉 TUN 再连（[#1923](https://github.com/pengchujin/aerial-tv/issues/1923)）。
- **原来的桌面、会员、小爱、账号和有线电视还在吗**：都在。BenTV电视桌面只换桌面，原来的桌面在 App 列表里（小米影视、PatchWall 从「桌面」磁贴进），小爱同学、小米账号、有线电视照常。开机广告是固件播的，去不掉。

## 它怎么接管桌面

国产电视大多只认自家桌面，待机时还会清理第三方 App。所以 BenTV电视桌面用一个无障碍服务，原桌面一出现就切回来（只看哪个窗口在前台，不读屏幕内容）；被清理后再靠通知监听让系统把它拉起来（不读通知）。老小米（Android 6）的桌面不报告窗口变化，守护改看系统的用量统计；有些酷开、创维固件不按标准方式启动桌面，守护也认得它们自己的桌面。原生 Android TV 上不需要这些，直接设成默认桌面就行。


## 支持的机型

见 Aerial 项目的[支持的机型](https://github.com/pengchujin/aerial-tv#支持的机型)。

- **Android 4.0–4.4**：用 [BenTV Lite](#lite)（第一版，测试版）。
- **不支持**：LG webOS、三星 Tizen、不带安卓兼容的华为鸿蒙智慧屏（HarmonyOS 4 带安卓 10 的 Vision 86 能用），以及 Android 4.0 以前的系统。
- **打不开 ADB**：老乐视、荣耀智慧屏、老康佳（看不到版本号）。
- **老电视或内存小的电视会卡**：1.48 起自动改用「流畅」效果（面板用纯色、去掉高光），也可以在 个性化 → 效果 里手动选。

### <a id="adapt"></a>装好了，但有地方不对？帮 BenTV电视桌面适配你的电视

按主页键回到原桌面、待机或开机后停在原桌面、信号源打开的口不对、亮度条没反应，选一种方式：

**1. 交给 Agent（最省事）**：发给能在电脑上运行命令的 Agent。它会自检，能改的当场改好（比如信号源编号），最后整理成一份报告，你看过再提交。

```text
请按 https://bentv.cn/adapt.md 给我的电视做 BenTV电视桌面适配。
电视 IP：<电视IP>
哪里不对：<比如：按主页键回到原桌面 / HDMI 2 打开的是 HDMI 1 / 待机后停在原桌面>

请先完整读完说明再动手，在我的电脑上亲自运行命令，不要只把步骤告诉我。
待机测试、重启电视之前先问我；不要卸载或停用任何系统应用。
最后把整理好的报告给我看，我同意后再提交到 GitHub。
```

**2. 用手机提交**：控制中心 → 个性化，扫二维码，手机页最下面「反馈问题 → 显示诊断信息 → 去 GitHub 反馈」。型号和版本会自动填进[机型适配模板](https://github.com/wearebug/BenTV/issues/new?template=device.yml)，诊断信息自动复制，粘贴进去就行。

电脑上也可以自己跑：`curl -fsSL https://bentv.cn/tools/report.sh | TV=<电视IP> bash`（只读）和 `curl -fsSL https://bentv.cn/tools/selftest.sh | TV=<电视IP> bash`（按主页键、打开设置，看 BenTV电视桌面能不能回来），把两份输出贴进模板。诊断信息不含账号、IP、Wi-Fi 名称和 App 列表。你的电视能正常用，也欢迎用[实测可用模板](https://github.com/wearebug/BenTV/issues/new?template=works.yml)告诉大家。

## 开发

需要 JDK 17、Android SDK 36。

```bash
./gradlew assembleStandardRelease assembleGuardRelease
BUILD=1 KEEP_ADB=1 TV=<电视IP> tools/install.sh
```

代码结构见 [ARCHITECTURE.md](docs/ARCHITECTURE.md)，现状和规则见 [HANDOFF.md](docs/HANDOFF.md)，各机型笔记在 [docs/devices/](docs/devices/)。

## 关于 BenTV电视桌面

BenTV电视桌面基于 [Aerial](https://github.com/pengchujin/aerial-tv) 修改而来。原项目是一个 tvOS 风格的 Android TV 桌面，作者 [pengchujin](https://github.com/pengchujin)，以 MIT 许可开源。本仓库保留了上游的提交历史，并按 MIT 许可的要求保留原始版权声明（见 [LICENSE](LICENSE)）；上游保留为 `upstream` 远端，便于合并原项目的更新。

相对上游已做的改动：

- 应用名改为 BenTV电视桌面（中文）/ BenTV Home（其他语言），Lite 版为 BenTV Lite；包名改为 `cn.bentv.launcher` / `cn.bentv.launcher.lite`，可与原版 Aerial 同时安装。
- 界面文案（五种语言、手机设置页）改为 BenTV；安装脚本、应用内更新检查与问题反馈链接指向本仓库 `wearebug/BenTV`。
- 桌面末尾固定显示小柚投屏（`tv.huan.xiaoyoucast`）和野草助手的图标：未安装时图标盖着灰色半透明遮罩，点击后从官网下载 TV 版 APK 并调起系统安装页；小柚投屏已安装后，开机和桌面每次回到前台都会拉起其后台投屏服务；安装完成后会打开一次小柚界面，让用户同意其用户协议 / 隐私政策（同意前投屏不会在局域网被发现）。
- 说明文档、部分脚本提示与日志仍沿用上游 Aerial 的内容。

## 许可

[MIT](LICENSE)。Inter 字体使用 [SIL Open Font License](FONT-LICENSE-OFL.txt)。系统 App 的图标用的是 [Material Symbols](https://github.com/google/material-design-icons)（Apache 2.0）。图标库里的磁贴图归各自的作者：[le5inioo](https://github.com/le5inioo) 画的那套来自 [#706](https://github.com/pengchujin/aerial-tv/issues/706)（原图和名字见他的 [aerial-mitv-mftr0](https://github.com/le5inioo/aerial-mitv-mftr0/tree/main/docs/tile-icons)，MIT），tvOS 版图标和当贝桌面的图归各 App 和当贝，手机页上每张图都注明了来源。天气用的国内城市表来自 [GeoNames](https://www.geonames.org)（CC BY 4.0），天气数据来自 [Open-Meteo](https://open-meteo.com)。

Aerial 是独立的开源项目，与 Apple、小米、TCL 等公司无关。航拍影片版权归 Apple，由 Apple 的服务器直接播放；每日精选图片来自必应。
