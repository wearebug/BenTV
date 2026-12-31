<div align="center">

<img src="docs/brand/icon.png" width="96" alt="BenTV Home icon">

# BenTV Home

> **BenTV Home is a modified version of [Aerial](https://github.com/pengchujin/aerial-tv) (aerial-tv).** The original project is by [pengchujin](https://github.com/pengchujin) and released under the MIT license.
> This repository is an independent derivative, with its code based on Aerial 2.38 (`e771a192`). The install instructions below follow upstream Aerial.

A home screen modeled on Apple TV: a build of Aerial with Xiaoyou Cast (小柚投屏, xytp.tv) and Yecao Helper (野草助手, yecao.me) added.<br>
Made for Xiaomi, TCL, Skyworth, Sony and other TVs sold in China, and runs on boxes and projectors too. It starts at boot and survives standby.

[中文](README.md) · **English**

<a href="https://bentv.cn/en/"><img alt="Website" src="https://img.shields.io/badge/Website-1f6feb?style=for-the-badge&logo=safari&logoColor=white"></a>
<a href="https://github.com/wearebug/BenTV/releases/latest"><img alt="Download APK" src="https://img.shields.io/badge/Download%20APK-34a853?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="#install"><img alt="Install" src="https://img.shields.io/badge/Install-d97757?style=for-the-badge&logo=gnubash&logoColor=white"></a>

<a href="https://github.com/wearebug/BenTV/releases/latest"><img alt="Version" src="https://img.shields.io/github/v/release/wearebug/BenTV?style=flat-square&label=version&color=2997ff"></a>
<a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-555555?style=flat-square"></a>
<img alt="Android TV 5.0+" src="https://img.shields.io/badge/Android%20TV-5.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white">
<a href="#lite"><img alt="Lite 4.0–4.4 beta" src="https://img.shields.io/badge/Lite-4.0%E2%80%934.4%20beta-f5a623?style=flat-square&logo=android&logoColor=white"></a>

![BenTV Home home screen](site/img/home.jpg)

</div>

## What this fork changes

- Package name changed to `cn.bentv.launcher`.
- Casting icon added: a tap downloads Xiaoyou Cast (小柚投屏), which brings AirPlay, DLNA, Huawei Cast+ and casting from TV mini-programs.
- Yecao Helper (野草助手) icon added: a tap downloads it, and it installs third-party apps.

<p align="center">
  <img src="site/img/app-grid.jpg" width="49%" alt="The app grid on the home screen">
  <img src="site/img/control-center.jpg" width="49%" alt="Control Center">
</p>

<p align="center">
  <img src="site/img/screensaver-aerial.jpg" width="49%" alt="BenTV Home screensaver">
  <img src="site/img/columns.jpg" width="49%" alt="Personalize, with four, five or six apps per row">
</p>

## Install

No root, no system apps touched, and you can undo it. Your computer and TV need to be on the same network.

### 1. Turn on ADB debugging

The menus on Chinese firmware are in Chinese; their names are in brackets.

| TV | How |
|---|---|
| **Xiaomi / Redmi** | Settings (设置) → About (关于) → press Model (产品型号) until developer mode is on, then Settings → Account & Security (账号与安全): turn on ADB debugging (ADB 调试) and Install unknown apps (安装未知来源的应用) |
| **TCL / FFALCON** | Settings (设置) → About (关于) → Device info (本机信息), quickly press Up Down Left Right, then turn on ADB under More (更多) |
| **Haier / MOOKA** | Press Source on the TV itself, then Left Left Up Right on the remote; in the factory menu turn on ADB 调试开关 and change nothing else |
| **Hisense / Vidda** | Settings (设置) → Sound (声音): turn off Dolby Atmos (杜比全景声). In Pro audio settings (专业音响设置) → Balance (声音平衡), quickly alternate OK and Menu until an M shows at the top left, then press Menu for the factory menu. Under Options (选项) change To Fac from U to M, change nothing else, and restart. Then Settings → All settings (全部设置): press Menu repeatedly for the stock Android settings, press Build 7 times, and turn on USB debugging and Wireless debugging in Developer options. The factory menu is risky if pressed wrong, and changing To Fac repeatedly can stop USB working until the TV is reset: change it once ([details](docs/devices/adb-by-brand.md)) |
| **OPPO (S1 included)** | Settings (设置) → System (系统) → About (关于本机) → Model (设备型号), press Up Up Right Right, then OK. Then Settings → System → Developer options (开发者选项): turn on USB debugging (USB 调试). The IP address is at the bottom of Settings → Network → the connected network |
| **Other Android TVs** | Settings → Device Preferences → About → press Build 7 times, then turn on USB debugging in Developer options |

The TV's IP address is under Settings → Network → the connected network. The first time you connect, a TV with a USB debugging switch asks whether to allow debugging: choose Always allow. TVs that only offer Wireless debugging show no such prompt; see the next paragraph.

**TVs that only offer Wireless debugging (no USB/network debugging toggle) on Android 11 and later pair before connecting** (such as Sony BRAVIA on Android 14; #747): these TVs have no plain port, so `adb connect <IP>:5555` alone does not work. On the TV open Settings → System → Developer options → **Wireless debugging** → **Pair device with pairing code**, then enter the IP:port from the pairing screen and the 6-digit code on the computer:

```bash
adb pair 192.168.1.20:37115   # the port on the TV's pairing screen (example; use the TV's)
# when it asks for the pairing code, type the 6 digits shown on the TV
adb connect 192.168.1.20:39201   # the other IP:port, on the main Wireless debugging screen (example)
```

Then install as usual. To use plain `<TV-IP>:5555` from now on, run `adb tcpip 5555` once connected; a computer that has paired does not pair again. `install.sh` and the agent in the [install guide](site/en/agent.md) walk through this step. Some TCL firmwares (Q10M, Q10L, Crane 6 Ultra and similar) have no pairing-code entry at all; there, authorize once over a USB cable as in the by-brand guide below.

A more detailed guide by brand, including TVs that cannot open ADB, is in [docs/devices/adb-by-brand.md](docs/devices/adb-by-brand.md) (Chinese).

### 2. Install

**With an agent (recommended)**: paste this into an agent that can run commands on your computer (Claude Code, Codex, WorkBuddy, Trae, Cursor, Doubao for desktop…):

```text
Please install BenTV Home, an open-source home screen for Android TV, on my TV, and make it the home screen the TV starts into.
TV IP address: <TV-IP>
Keep ADB debugging on: yes

The install guide is here: https://bentv.cn/en/agent.md
(If you can't open it, use https://raw.githubusercontent.com/wearebug/BenTV/main/site/en/agent.md)

Read the whole guide before you start. Then run the commands yourself on my computer; don't just tell me the steps. Tell me when I need to do something on the TV.
At the end, paste the raw output of these commands from the "Check" section, not just "it worked":
- adb shell "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
- adb shell settings get secure enabled_accessibility_services
- adb shell "dumpsys window | grep mCurrentFocus" after pressing Home
```

Phone apps and web chats, including Doubao on a phone, only tell you the steps; they can't run anything. Use a desktop build that can (Doubao for desktop or Doubao Work, WorkBuddy, Qwen for desktop, Trae, Claude Code, Codex…). When the agent says it's done, check that the `mCurrentFocus` output it pastes includes `cn.bentv.launcher`.

**USB drive (no computer)**: copy an APK to a USB drive and open it with the TV's file manager.

| Download | For |
|---|---|
| [bentv-standard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-standard.apk) | Android 5.0 and later; try this first |
| [bentv-guard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-guard.apk) | when standard is refused because the TV won't install home-screen apps |
| [bentv-lite.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-lite.apk) | Android 4.0-4.4 (see [BenTV Lite](#lite) below) |

Then press Home: if Android asks which app to use, choose BenTV Home, then Always, and you're done (stock Android TV usually works this way). If Home goes straight back to the old launcher without asking (most Chinese-brand TVs), open BenTV Home from the app list; it shows "Make BenTV Home Your Home Screen", whose entries open the TV's settings for the home guard (Accessibility) and notification access. If the TV's settings don't have them, BenTV Home works only as an ordinary app; to take over Home, run the command below or hand it to an agent once (it installs over, settings stay).

**Without a computer**: users have installed BenTV Home with the phone apps Beetle ADB (甲壳虫 ADB 助手) and Super Xiaoai (超级小爱); we haven't tested each one. The steps are the same as the Windows ones above; once it's installed, run the check from a computer if you can (see [Check](site/en/agent.md#check-required)).

**One command (macOS / Linux)**:

```bash
curl -fsSL https://bentv.cn/install.sh | KEEP_ADB=1 TV=192.168.1.20 bash
```

On a TV that only offers Wireless debugging (step 1), `export ADB_PAIR=<pairing-screen IP:port> ADB_CODE=<6-digit code> ADB_CONNECT=<main-screen IP:port>` before running that command; one with no pairing-code entry (TCL Q10M, Q10L, Crane 6 Ultra and similar) first follows the [by-brand guide](docs/devices/adb-by-brand.md), authorizing once over a USB cable and running `adb tcpip 5555`, then runs the command as usual.

**By hand**: download [bentv-standard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-standard.apk). On a TV that only offers Wireless debugging (step 1), do one of these first, then run the commands:

- **With a pairing-code entry** (Sony BRAVIA on Android 14 and similar): pair as in step 1 and run `adb tcpip 5555` once connected, so the first line of the commands is 5555; without that, use the IP:port from the main Wireless debugging screen on the first line; the rest is the same.
- **Without a pairing-code entry** (TCL Q10M, Q10L, Crane 6 Ultra and similar): follow the [by-brand guide](docs/devices/adb-by-brand.md) to connect the TV to a computer with a USB cable, then run `adb tcpip 5555` once authorized; until then, the first line's `adb connect <TV-IP>:5555` does not work.

```bash
adb connect 192.168.1.20:5555
adb install -r bentv-standard.apk
adb shell pm grant cn.bentv.launcher android.permission.WRITE_SECURE_SETTINGS
adb shell cmd notification allow_listener cn.bentv.launcher/cn.bentv.launcher.guard.RevivalListener
adb shell appops set cn.bentv.launcher SYSTEM_ALERT_WINDOW allow
adb shell am start -n cn.bentv.launcher/.MainActivity
adb shell cmd package compile -m speed -f cn.bentv.launcher
```

The last line makes BenTV Home smoother on the TV: run it about 5 seconds after BenTV Home shows, and it takes some tens of seconds. Without it, BenTV Home is only compiled at its next update from Control Center.

On Windows, use an agent, or follow the Windows steps in the [install guide](site/en/agent.md).

**Updating**: from 1.32, Control Center shows New Version when there is one; choose Download and Install there and confirm in the TV's own installer (checked on Xiaomi and TCL). BenTV Home comes back afterwards with every setting kept. On TVs that do not let apps install apps, updating means running the install command again: the update page has a QR code that opens this TV's command on a phone, ready to copy or to hand to an agent. 1.31 and earlier have no such button, so this once, run the install command again.

<a id="lite"></a>

### Android 4.0–4.4: BenTV Lite (beta)

TVs and boxes on Android 4.0–4.4 cannot run the full app (its UI framework needs Android 5.0), so there is a separate **BenTV Lite**: package `cn.bentv.launcher.lite`, looking the same as the full app.

> **Lite is at its first release (1.0), a beta.** It was tested on Android 4.0.4 / 4.4.4 emulators and on newer Xiaomi and TCL TVs, not yet on a real 4.x TV, and may still have many small problems. **It is for Android 4.0–4.4 only**; on Android 5.0 and later use the full app above. Report problems with the [device support form](https://github.com/wearebug/BenTV/issues/new?template=device.yml), with Lite in the title.

**One command (macOS / Linux)**: the same command as the full app; the script installs Lite by itself on an Android 4.x TV. To ask for it:

```bash
curl -fsSL https://bentv.cn/install.sh | TV=192.168.1.20 bash -s lite
```

**By hand**: download [bentv-lite.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-lite.apk), then:

```bash
adb connect 192.168.1.20:5555
adb install -r bentv-lite.apk
adb shell pm grant cn.bentv.launcher.lite android.permission.WRITE_SECURE_SETTINGS   # for brightness; Android 4.0 refuses it, which is fine
adb shell am start -n cn.bentv.launcher.lite/.HomeActivity
```

**USB drive**: copy `bentv-lite.apk` to a drive and open it with the TV's file manager.

**Afterwards**: press **Home** on the remote; when Android asks which app to use, choose **BenTV Lite**, then **Always**. If no question comes and the old launcher opens, the firmware keeps Home for its own launcher: open Lite from the app list.

**Differences from the full app**: no Home Guard (accessibility takeover), so Home and boot depend on Android's default home; no aerial wallpaper, My Videos wallpaper, input tiles (4.x has no TV input framework; the Inputs button opens the TV's own input panel) or in-app updates (update by installing again; settings are kept). The aerial screensaver, photos and the daily picture, clocks, folders, the press-and-hold menu, Control Center, Personalize and the phone page are all there. More in [docs/LITE.md](docs/LITE.md) (Chinese).

**Undo**: on the TV, Settings → Apps → BenTV Lite → Clear defaults, then press Home and pick the old launcher; or uninstall it: `adb uninstall cn.bentv.launcher.lite` (the one command's `bash -s restore --uninstall` removes it too).

### Undo

```bash
curl -fsSL https://bentv.cn/install.sh | TV=192.168.1.20 bash -s restore
```

Add `--uninstall` (`bash -s restore --uninstall`) to remove BenTV Home as well. Without bash (Windows), the adb commands one by one are under [Undo in the install guide](site/en/agent.md#undo).

To have an AI do it (it needs to run commands on a computer), paste this:

```text
Please follow the "Undo" section of https://bentv.cn/en/agent.md to give my TV (IP address: <TV-IP>) its original home screen back, without uninstalling BenTV Home.
Run the commands yourself on my computer, and at the end paste the raw output of settings get secure enabled_accessibility_services and of dumpsys window | grep mCurrentFocus after pressing Home.
```

### Troubleshooting

- **Will it work on my TV?** See [Supported TVs](#supported-tvs) below.

- **Installed only the APK from a USB stick**: from 1.32 BenTV Home has an icon in the TV's app list and, when opened, shows how to make it the Home screen. With the APK alone, Home, power-on and wake still go to the old launcher; run the command above or hand it to an agent once more (it installs over, settings stay).
- **TCL shows a 多屏互动 prompt**: press Right, then OK, to choose 同意 (Agree).
- **Skyworth: `adb install` fails with `INSTALL_FAILED_USER_RESTRICTED`**: run `adb shell settings put global verifier_verify_adb_installs 0`, then install again (from a user's report; see the [agent guide](site/en/agent.md#common-cases)).
- **The firmware won't install home-screen apps**: add `-s guard` to the end of the command, or use [bentv-guard.apk](https://github.com/wearebug/BenTV/releases/latest/download/bentv-guard.apk).
- **What `KEEP_ADB=1` does**: Xiaomi turns ADB off after standby; with it, BenTV Home turns it back on so you can update later.
- **ADB is on but the computer cannot connect**: a proxy or VPN on the computer in TUN mode can take over local connections; turn TUN off and connect again ([#1923](https://github.com/pengchujin/aerial-tv/issues/1923)).
- **Do my apps, subscriptions, Xiaoai, account and cable TV stay?** Yes. BenTV Home only replaces the home screen. The old home screen is in the app list (Xiaomi Video and PatchWall open from the 桌面 tile), and Xiaoai, the Xiaomi account and cable TV work as before. A boot ad comes from the firmware and stays.

## How it stays your home screen

Most TVs sold in China only accept their own home screen and clear third-party apps in standby. So BenTV Home uses an accessibility service to switch back whenever the stock home screen appears (it only looks at which window is in front, never at what's on screen), and a notification listener to get the system to restart it after a kill (it reads no notifications). Old Xiaomi sets on Android 6 report no window changes from their home screen, so there the guard reads the system's usage stats; it also knows the home screens some Coocaa and Skyworth firmware start in their own way. Stock Android TV needs none of this: BenTV Home is simply the default home screen.

## Supported TVs

See [Supported TVs](https://github.com/pengchujin/aerial-tv#支持的机型) in the Aerial project.

- **Android 4.0–4.4**: [BenTV Lite](#lite) (first release, a beta).
- **Not supported**: LG webOS, Samsung Tizen, Huawei Vision sets without Android compatibility (the Vision 86 on HarmonyOS 4 with Android 10 works), and Android older than 4.0.
- **Can't open ADB**: old LeTV sets, Honor Vision, old Konka models (no version number to tap).
- **Slow or low-memory TVs**: from 1.48 BenTV Home picks Lite effects on its own (solid panels, no highlights); you can also choose it in Personalize → Effects.

### <a id="adapt"></a>Installed, but something is off? Help adapt BenTV Home to your TV

Home goes back to the old launcher, standby or a restart ends there, an input opens the wrong port, the brightness slider does nothing. Pick one:

**1. Hand it to an agent (easiest)**: send this to an agent that can run commands on your computer. It tests the TV, fixes on the spot what it can (input numbers, say), and writes a report for you to read before it is posted.

```text
Please adapt BenTV Home to my TV, following https://bentv.cn/en/adapt.md
TV IP: <tv-ip>
What is wrong: <e.g. Home goes back to the old launcher / HDMI 2 opens HDMI 1 / ends on the old launcher after standby>

Read the whole guide first, then run the commands on my computer yourself instead of listing them.
Ask me before a standby test or restarting the TV; do not uninstall or disable any system app.
Show me the finished report, and post it to GitHub only once I agree.
```

**2. Send it from your phone**: Control Center → Personalize, scan the QR code, and at the bottom of the phone page choose Report a Problem → Show Diagnostics → Report on GitHub. The model and the version fill the [device support form](https://github.com/wearebug/BenTV/issues/new?template=device.yml), and the diagnostics are copied for you to paste.

On a computer you can also run `curl -fsSL https://bentv.cn/tools/report.sh | TV=<tv-ip> bash` (reads only) and `curl -fsSL https://bentv.cn/tools/selftest.sh | TV=<tv-ip> bash` (presses Home, opens the settings, checks that BenTV Home comes back) and paste both into the form. The diagnostics hold no accounts, addresses, Wi-Fi names or app lists. If your TV just works, tell others with the [works-on-my-TV form](https://github.com/wearebug/BenTV/issues/new?template=works.yml).

## Development

Needs JDK 17 and Android SDK 36.

```bash
./gradlew assembleStandardRelease assembleGuardRelease
BUILD=1 KEEP_ADB=1 TV=<TV-IP> tools/install.sh
```

See [ARCHITECTURE.md](docs/ARCHITECTURE.md) for the code, [HANDOFF.md](docs/HANDOFF.md) for the current state and rules, and [docs/devices/](docs/devices/) for notes on each TV.

## About BenTV Home

BenTV Home is based on [Aerial](https://github.com/pengchujin/aerial-tv), a tvOS-style Android TV home screen by [pengchujin](https://github.com/pengchujin), released under the MIT license. This repository keeps the upstream commit history and the original copyright notice as the MIT license requires (see [LICENSE](LICENSE)); upstream is kept as the `upstream` remote so its changes can still be merged.

Changes from upstream so far:

- The app is renamed to BenTV电视桌面 in Chinese and BenTV Home in other languages (BenTV Lite for the Lite build), and the package to `cn.bentv.launcher` / `cn.bentv.launcher.lite`, so it installs alongside the original Aerial.
- UI text (all five languages, phone setup page) now says BenTV; the install scripts, in-app update check and issue links point at `wearebug/BenTV`.
- 小柚投屏 (Xiaoyou Cast, `tv.huan.xiaoyoucast`) and 野草助手 have fixed tiles at the end of Home: while not installed each tile carries a grey veil and a tap downloads the TV build from its official site and opens the system install page; once Xiaoyou Cast is installed, Home starts its background cast service at boot and whenever it comes to the front; right after the install the app's own UI opens once so the owner can accept its user agreement / privacy policy (until then the cast service is not visible on the LAN).
- Docs, some script messages and log lines still say Aerial.

## License

[MIT](LICENSE). The Inter font is under the [SIL Open Font License](FONT-LICENSE-OFL.txt). System app icons use [Material Symbols](https://github.com/google/material-design-icons) (Apache 2.0). The icon library's pictures belong to their authors: the set by [le5inioo](https://github.com/le5inioo) comes from [#706](https://github.com/pengchujin/aerial-tv/issues/706) (originals and names in his [aerial-mitv-mftr0](https://github.com/le5inioo/aerial-mitv-mftr0/tree/main/docs/tile-icons), MIT); the tvOS icons and Dangbei Launcher's pictures belong to each app and to Dangbei. The phone page names the source of every picture. The list of Chinese cities for the weather is from [GeoNames](https://www.geonames.org) (CC BY 4.0), the weather from [Open-Meteo](https://open-meteo.com).

Aerial is an independent open-source project, not affiliated with Apple, Xiaomi, TCL or any other company. The aerial films belong to Apple and play from Apple's servers; the photo of the day comes from Bing.
