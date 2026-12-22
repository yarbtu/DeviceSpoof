# 设备伪装（DeviceSpoof）2.1.0

**语言 / Languages:** [简体中文](#设备伪装devicespoof210) | [English](#devicespoof-210-english)

[![Build Debug APK](https://github.com/yarbtu/DeviceSpoof/actions/workflows/build.yml/badge.svg)](https://github.com/yarbtu/DeviceSpoof/actions/workflows/build.yml)

一个面向 LSPosed 的设备伪装模块：按应用分别伪装设备型号、设备标识、网络信息、运营商和 GPS 定位信息。

> 仅用于学习研究与隐私保护，请在合法合规的前提下使用。

## 2.1.0 更新亮点

- **主页滑动切页**：通配 / 分流 / 定制三个标签支持左右跟手滑动切换，带阻尼回弹与减速动画；滑动期间使用硬件层并延后刷新，最高请求 90Hz 刷新率，切页更顺滑。
- **全球国家与运营商补全**：内置国家/地区扩充到 220 个；选择语言地区时自动匹配时区、首都经纬度，并随机生成对应运营商的运营代码、名称、国家代码、IMSI、ICCID 及符合当地位数的本机号码（无资料时留空）。
- **机型选择改版**：设备型号页删除主板、硬件、显示版本、引导程序与序列号；选择机型改为「选择品牌」按钮 + 品牌列表，选中机型直接回填。
- **交互细节与提示优化**：运营商页「随机国家/地区」改为锚定当前国家的「随机」；反馈提示改为顶部纯文字显示，紧贴状态栏；删除无用字段、旧 Hook 与冗余资源。
- 优化了一些小细节。
## 2.0 更新亮点

### 全新应用图标

- 新图标以“盾牌 + 白色手机 + 绿色对勾”为核心视觉，传达保护设备隐私与伪装生效的含义。
- 底色采用与应用界面一致的 `#C7D1DA` 蓝灰色，并制作成自适应图标（Adaptive Icon），在不同桌面形状下都能保持一致观感。
- 已删除旧版图标资源及无用的图标。

### 交互页面重构

界面重做为浅色主题，底部导航统一为 **通配 / 分流 / 定制** 三个标签，图标在上、文字居中在下。

- **通配页**
  - 顶部为“通配列表”入口，点开后以浮层展示正在使用通配库的应用列表。
  - 下方“通配设置”包含 5 个可收起的分类：**设备型号、设备标识、网络信息、运营商、GPS定位**。
  - 点击任一分类会弹出居中的圆角详细设置面板，按分类保存为通用模板。
- **分流页**
  - 顶部为模糊搜索框，下方显示 LSPosed 连接状态；未连接时提示“请在 LSPosed 勾选需要配置的应用”。
  - 只列出已在 LSPosed 作用域内勾选、但尚未分流的应用（应用名 + 小字包名）。
  - 点击应用后选择分流到 **通配库** 或 **定制库**。
- **定制页**
  - 顶部为模糊搜索框，下方列出已分流到定制库的应用。
  - 每个应用右侧显示配置状态：绿色“已配置”或灰色“未配置”。
  - 点击应用进入与通配页相同的分类设置面板，但配置只对当前应用生效。
- **统一交互**
  - 通配列表、分流列表、定制列表均支持**右滑露出删除按钮**；删除后应用回到分流列表，其在通配库/定制库中的配置同时清空。
  - 所有二级弹窗（分流选择、分类设置、详细说明等）统一为自定义米白圆角弹窗，替换系统默认 AlertDialog，与整体主题保持一致。
  - 右上角提供“详细说明”入口，内含 LSPosed 状态、配置统计和项目仓库地址。

### 交互逻辑优化

- 统一分流规则：模块与配置提供端只识别 `route_general` / `route_single` 两类路由，移除旧版分散的状态判断。
- 清理旧版 `targets`、`on_`、`v_` 兼容逻辑，仅在启动时保留一次性的数据迁移。
- 修复无 `json_blob` 时本地配置无法同步分流表的问题，配置发布更可靠。
- 增加 LSPosed 连接状态检测与作用域过滤：只展示模块作用域内的应用。
- 统一中文术语为“通配库 / 定制库”，并补全英文界面，跟随系统语言自动切换。
- 修复 ColorOS 等系统下应用资源配置以 `en_US` 开头导致始终显示英文的问题。
- 删除源码不再使用的旧图标、旧资源。

## 使用方法

1. 安装 APK，在 LSPosed 管理器中启用「设备伪装」模块。
2. 在模块作用域中勾选需要伪装的应用，重启目标应用（必要时重启手机）。
3. 打开「设备伪装」：
   - 到 **分流** 页把作用域内的应用分配到 **通配库** 或 **定制库**；
   - 到 **通配** 页设置通用模板（5 个分类可分别展开配置）；
   - 到 **定制** 页为单个应用设置独立配置。
4. 若显示“LSPosed 未连接”，重新打开本应用即可自动补同步配置。

## 构建

环境要求：JDK 17、Android SDK（compileSdk 36）。

```bash
# Debug APK
gradle assembleDebug

# Release APK（可选签名，通过环境变量 KEYSTORE_FILE / KEYSTORE_PASS / KEY_ALIAS / KEY_PASS 配置）
gradle assembleRelease
```

产物位于 `app/build/outputs/apk/`。

## 项目结构

```
app/src/main/java/com/devicespoof/module/
├── App.kt              应用入口与数据迁移
├── MainActivity.kt     主界面与三个标签页
├── UiKit.kt            自定义界面组件（圆角弹窗、右滑删除等）
├── CategoryEditor.kt   分类配置编辑器
├── SpoofStore.kt       配置存储与分流数据
├── RemotePrefs.kt      LSPosed 配置同步
├── ConfigProvider.kt   配置提供端
├── HookEngine.kt       设备信息 Hook 引擎
├── ModuleMain.kt       模块入口
├── Presets.kt          设备预设数据
└── Schema.kt           配置字段定义
```

## 已知限制

- 需要 LSPosed 环境，不支持无 Root / 非 LSPosed 设备。
- 部分应用会检测 Hook 或校验系统返回值，可能无法生效。
- 不同 Android 版本与厂商 ROM 的系统接口存在差异，伪装效果以实际测试为准。

---

# DeviceSpoof 2.1.0 (English)

**Language:** [简体中文](#设备伪装devicespoof210) | [English](#devicespoof-210-english)

An LSPosed module for per-app device spoofing: device model, identifiers, network information, carrier and GPS location.

> For learning, research and privacy protection only. Use it legally and responsibly.

## What's New in 2.1.0

- **Swipe between tabs**: General / Route / Custom pages now follow your finger horizontally, with edge resistance, fling support and decelerated settle animations. Pages use hardware layers while moving and refresh after settling; the app requests a 90Hz display mode for smoother motion.
- **Complete country & carrier data**: Built-in countries/regions expanded to 220. Picking a locale now also sets timezone and capital coordinates, and generates matching carrier code, name, country code, IMSI, ICCID and a local-length phone number (left blank when unavailable).
- **Reworked model picker**: Removed motherboard, hardware, display, bootloader and serial fields; pick a brand via the "Pick brand" button and tap a model to fill it in.
- **Interaction polish**: Carrier "Random" is anchored to the current country; feedback toasts are plain text at the very top; dead fields, legacy hooks and unused resources were cleaned up.
- Tweaked a few minor details.
## What's New in 2.0

### New App Icon

- The new icon centers on a **shield + white phone + green check mark**, conveying device privacy protection and active spoofing.
- The background uses the same `#C7D1DA` blue-gray as the app UI, shipped as an adaptive icon so it looks consistent across launcher shapes.
- Removed the old launcher icon resources and unused icons.

### Redesigned Interaction

The UI now uses a light theme. The bottom navigation has three tabs — **General / Route / Custom** — with icons above centered labels.

- **General**
  - A “General List” entry at the top opens an overlay showing apps currently using the general library.
  - “General Settings” contains five collapsible categories: **Device Model, Device Identity, Network Info, Carrier, GPS Location**.
  - Tapping a category opens a centered rounded panel for detailed settings, saved as the shared template.
- **Route**
  - A fuzzy search box at the top, followed by the LSPosed connection status. When disconnected, it shows “Please enable the target apps in LSPosed scope”.
  - Lists only apps enabled in LSPosed scope that are not routed yet (app name with the package name below).
  - Tap an app to route it to the **General library** or the **Custom library**.
- **Custom**
  - A fuzzy search box at the top and the list of apps routed to the custom library below.
  - Each app shows its status on the right: green “Configured” or gray “Not configured”.
  - Tap an app to open the same five-category editor as General, but settings apply only to that app.
- **Consistent Interactions**
  - All lists support **swipe right to reveal Delete**; deleting moves the app back to the Route list and clears its configuration in both libraries.
  - All secondary dialogs (routing choice, category editor, info) use the same custom off-white rounded style instead of the system AlertDialog.
  - The top-right “Details” entry shows LSPosed status, configuration statistics and the repository address.

### Interaction Logic Improvements

- Unified routing rules: the module and config provider only recognize `route_general` / `route_single`; legacy scattered state checks were removed.
- Removed legacy `targets`, `on_` and `v_` compatibility logic; only a one-time migration remains at startup.
- Fixed the issue where the routing table was not synced when `json_blob` was absent, making config publishing more reliable.
- Added LSPosed connection detection and scope filtering, so only apps in the module scope are listed.
- Unified terminology as “General library / Custom library” and completed English localization with automatic system-language switching.
- Fixed the issue on ColorOS and similar systems where apps stayed in English because their resource locales started with `en_US`.
- Removed legacy icons and resources no longer used by the source.

## Usage

1. Install the APK and enable the DeviceSpoof module in the LSPosed manager.
2. Tick the target apps in the module scope, then restart them (or reboot the device if needed).
3. Open DeviceSpoof:
   - Go to **Route** and assign apps in scope to the **General library** or **Custom library**;
   - Go to **General** to configure the shared template across the five categories;
   - Go to **Custom** to configure individual apps.
4. If “LSPosed not connected” appears, reopen the app to sync the configuration automatically.

## Build

Requirements: JDK 17 and Android SDK (compileSdk 36).

```bash
# Debug APK
gradle assembleDebug

# Release APK (optional signing via KEYSTORE_FILE / KEYSTORE_PASS / KEY_ALIAS / KEY_PASS)
gradle assembleRelease
```

Outputs are placed under `app/build/outputs/apk/`.

## Project Structure

```
app/src/main/java/com/devicespoof/module/
├── App.kt              App entry and data migration
├── MainActivity.kt     Main UI and the three tabs
├── UiKit.kt            Custom widgets (rounded dialogs, swipe-to-delete, etc.)
├── CategoryEditor.kt   Category settings editor
├── SpoofStore.kt       Configuration storage and routing data
├── RemotePrefs.kt      LSPosed config sync
├── ConfigProvider.kt   Config provider
├── HookEngine.kt       Device-info hook engine
├── ModuleMain.kt       Module entry
├── Presets.kt          Device preset data
└── Schema.kt           Config field definitions
```

## Known Limitations

- Requires LSPosed; rooted devices without LSPosed are not supported.
- Some apps detect hooks or verify system return values and may not be affected.
- System APIs differ across Android versions and vendor ROMs; actual results depend on the target device.
