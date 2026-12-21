# 设备伪装（DeviceSpoof）

**语言 / Languages:** 简体中文 | [English](#english) | [日本語](#日本語) | [한국어](#한국어) | [Deutsch](#deutsch) | [Español](#español) | [Français](#français)

一个 Xposed / LSPosed 模块：按应用把设备型号、标识、网络与运营商信息伪装成另一台设备，所有改动只对勾选的目标应用生效，不修改系统本身。

## 功能

- **机型库（v1.2.0，20 个品牌 · 167 款）**：数据在 `assets/models.json`，全部来自公开的真实设备指纹（TheFreeman193/PIFS），Build 字段（BRAND / MANUFACTURER / MODEL / DEVICE / PRODUCT / ID / FINGERPRINT）原样保留；机型库未提供的 board / hardware / display / bootloader 留空不写入。品牌：三星、Google、小米、红米、华为/荣耀、金立、一加、魅族、中兴、努比亚、传音 Infinix、摩托罗拉、索尼、华硕、联想、HTC、LG、TCL、诺基亚、酷派。可用 `tools/gen_models.js`（配合 `tools/pifs.csv`）重新生成。
- **两级机型选择（v1.2.0）**：点「选择机型」弹出对话框，顶部为模糊搜索框（支持品牌名、机型名、型号代码、设备代号，空格分词），上方为品牌框、下方为该品牌的型号框，点型号直接填充并关闭；不可用字段自动清空。
- **GPS 定位伪装 + 地图选点（v1.3.0）**：新增字段 `GPS 纬度 Latitude` / `GPS 经度 Longitude`。选择或随机国家/地区时，自动填入该国首都坐标（103 个国家/地区全部内置首都名称与坐标）；点纬度右侧「地图选点」打开对话框：顶部可搜索内置离线地名库（`assets/places.json`，各国首都 + 主要城市），中部内嵌 Leaflet + OpenStreetMap 瓦片地图（可点击/拖动标记选点，瓦片需联网，无网时仍可选点），底部经纬度可直接手动输入。Hook 点：`LocationManager.getLastKnownLocation / getLastLocation`、`Location.getLatitude / getLongitude`。仅影响 `android.location` 框架 API，Google Play 服务 `FusedLocationProviderClient` 的定位来自 GMS 进程，无法拦截。
- **一键随机**：从全部 167 款机型中随机 + 随机 Android ID / IMEI（带 Luhn 校验位）/ MEID / 序列号 / Wi-Fi MAC / BSSID / SSID / 蓝牙 MAC。
- **国家/地区档案（103 个）**：亚洲 40、非洲 12、北美 3、南美 10、欧洲 34、大洋洲 4；运营商代码、运营商名称、国家码、IMSI、ICCID、手机号、时区、语言一起切换并保持自洽。
- **语言地区下拉 + 模糊搜索**：语言地区字段右侧点「选择」打开下拉列表，可按 `en`、`日本`、`zh-TW` 等关键字模糊搜索；选中后**自动把时区设为该地区默认时区**（如 `ja-JP → Asia/Tokyo`）。手动输入语言地区后失焦也会自动匹配。
- **生效应用模糊搜索**：生效应用选择框顶部有搜索框，可按应用名或包名模糊搜索（支持空格分词），勾选状态在过滤时不会丢失。
- **按应用单独配置（v1.4.0，继承默认 + 单独覆盖）**：所有已勾选的生效应用默认共用一份「默认配置」；首页「当前编辑：默认配置」按钮可切换配置对象——选择「为某个已生效应用单独配置」会先复制一份默认配置作为该 APP 的初始配置，修改并保存后只对该 APP 生效，其它 APP 继续跟随默认。单独配置过的 APP 可随时点「恢复为跟随默认」删除。配置同步时远程偏好写入 `json_blob`（默认）与 `app_blobs`（`{包名: blob}`）；目标进程优先取自己包名的单独配置，没有则用默认配置；单独配置是否生效仍以默认配置的 `targets` 白名单为准。
- **运营商 / 定位加强（v1.4.1）**：运营商相关除 `TelephonyManager.getSimOperator / getSimOperatorName / getNetworkOperator / getNetworkOperatorName / getSimCountryIso` 外，新增拦截 `TelephonyManager.getSimCarrierIdName / getSimSpecificCarrierIdName`、`ServiceState.getOperatorAlphaLong / getOperatorAlphaShort / getOperatorNumeric`、`SubscriptionInfo.getCarrierName / getDisplayName / getIsoCountryCode / getCountryIso / getMcc / getMnc / getMccString / getMncString`（覆盖通过 `SubscriptionManager` 读取运营商的 APP）。定位新增 `LocationManager.getCurrentLocation(...)`（Android 11+ 异步回调接口）。仍无法拦截 Google Play 服务 FusedLocationProviderClient 与 TelephonyCallback 推送。
- **网卡 MAC 补漏（v1.4.3）**：新增 Hook `java.net.NetworkInterface.getHardwareAddress()`，对 `wlan* / eth* / swlan* / ap* / p2p*` 接口返回配置的 `wifi_mac`，防止设备信息类 APP 绕过 `WifiInfo.getMacAddress()` 读到真实 Wi-Fi MAC。
- **逐项开关**：每个字段前有复选框，只对勾选且非空的字段生效。
- **生效应用**：可指定只对某些应用生效；不选时作用于 LSPosed 作用域内的全部应用。
- **配置同步**：通过 `XSharedPreferences` + 模块导出的 `ContentProvider` 双通道把配置传给被 Hook 的应用。

## 实现方式（v1.1.0 起）

- 使用 **LSPosed 现代 API（libxposed API 101）**：`META-INF/xposed/module.prop`（`minApiVersion=101`）+ `META-INF/xposed/java_init.list`（入口 `com.devicespoof.module.ModuleMain`），不再使用旧版 Xposed API 82。
- 配置走 LSPosed **远程偏好**：模块 App（`App` + `RemotePrefs`）通过 `io.github.libxposed:service` 的 `XposedServiceHelper` 连接框架，用 `XposedService.getRemotePreferences("devicespoof")` 写入；目标进程用 `XposedInterface.getRemotePreferences("devicespoof")` 读取。依赖合并进清单的 `io.github.libxposed.service.XposedProvider`（authority=`com.devicespoof.module.XposedService`）。
- 读不到远程偏好时退回 `ContextWrapper.attachBaseContext` + `ConfigProvider` 兜底。
- 保存配置使用同步 `commit()` 落盘，避免刚保存就打开目标应用时读到旧配置。
- 日志统一写入 LSPosed 日志，标签 `DeviceSpoof`（成功时可见 `hooked <包名> with N fields`）。

## 覆盖的 Hook 点

| 分类 | Hook 点 |
| --- | --- |
| Build | `Build.BRAND / MANUFACTURER / MODEL / DEVICE / PRODUCT / BOARD / HARDWARE / DISPLAY / ID / BOOTLOADER / FINGERPRINT / SERIAL`、`Build.getSerial()` |
| 系统属性 | `android.os.SystemProperties.get(...)`（`ro.product.*`、`ro.serialno`、`ro.build.fingerprint`、`persist.sys.timezone` 等） |
| 设备标识 | `Settings.Secure.getString(..., "android_id")` / `getStringForUser`、`TelephonyManager.getDeviceId / getImei / getMeid` |
| 网络 | `WifiInfo.getMacAddress / getBSSID / getSSID`、`BluetoothAdapter.getAddress` |
| SIM / 运营商 | `TelephonyManager.getSubscriberId / getSimSerialNumber / getSimOperator / getSimOperatorName / getNetworkOperator / getNetworkOperatorName / getSimCountryIso / getNetworkCountryIso / getLine1Number / getMsisdn` |
| 系统环境 | `TimeZone.getDefault()`、`Locale.getDefault()` |

## 目录结构

```
DeviceSpoof/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── assets/xposed_init              # Xposed 入口类声明
│   ├── java/com/devicespoof/module/
│   │   ├── MainActivity.kt             # 配置界面（纯代码构建 UI）
│   │   ├── HookEntry.kt                # IXposedHookLoadPackage 入口
│   │   ├── HookEngine.kt               # 各项 Hook 实现
│   │   ├── ConfigProvider.kt           # 配置读取 ContentProvider
│   │   ├── Presets.kt                  # 机型/国家预设 + 随机生成器
│   │   └── Schema.kt                   # 字段定义与配置打包
│   └── res/values/{strings,colors,styles}.xml
├── build.gradle.kts / settings.gradle.kts
└── .github/workflows/build.yml         # GitHub Actions 自动构建
```

## 构建

本地（需 JDK 17 + Android SDK 35）：

```bash
gradle assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

或推送到 GitHub 后由 Actions 自动构建，在 Actions 的 Artifacts 里下载 `DeviceSpoof-debug`。

## 使用

1. 在 LSPosed管理器中启用「设备伪装」，勾选需要伪装的目标应用（作用域）。
2. 打开「设备伪装」，点「选择机型」或「随机全部」，按需调整字段开关；在「生效应用」里可进一步限定应用（不选 = 作用域内全部）。
3. 点「保存并应用」。
4. **强行停止目标应用**（设置 → 应用 → 强行停止）再重新打开。

## 已知限制

- 只影响被 Hook 应用通过 Java/Kotlin 层读取到的值；应用若带反调试/反 Hook 检测（校验 `/proc`、maps、签名、原生层直读 syscall），可能被识别。
- 原生层直读 `/proc/cpuinfo`、`/sys` 等文件的内容未做伪装。
- GPS 位置、eSIM/EID、OAID、CPU/GPU 渲染器信息未包含在本版本中。
- IMEI / IMSI / SIM 相关字段只在目标应用有对应读取权限时才会被读取，伪装本身不会授予权限。
## English

**DeviceSpoof** is an Xposed / LSPosed module that lets you spoof device model, identifiers, network and carrier information per app. Changes only apply to selected target apps and do not modify the system itself.

### Features

- **Device model library**: 167 real device fingerprints from 20 brands, with a two-level brand/model picker and fuzzy search.
- **GPS spoofing + map picker**: 103 country/region presets with capital coordinates, a built-in offline place database, and an interactive Leaflet + OpenStreetMap picker.
- **One-click randomize**: device model, Android ID, IMEI (with Luhn check digit), MEID, serial number, Wi-Fi MAC / BSSID / SSID, Bluetooth MAC, and more.
- **Country/region profiles**: carrier code/name, MCC/MNC, IMSI, ICCID, phone number, time zone, and locale switch together and stay consistent.
- **Per-app configuration**: all target apps share the default configuration; individual apps can override it or fall back to default.
- **Field-level switches**: only checked and non-empty fields take effect.
- **Carrier & location hooks**: covers `TelephonyManager`, `ServiceState`, `SubscriptionInfo`, `LocationManager`, `WifiInfo`, and `NetworkInterface.getHardwareAddress()`.
- **Configuration sync**: XSharedPreferences + module ContentProvider, with LSPosed Remote Preferences.

### Usage

1. Enable DeviceSpoof in LSPosed Manager and select the target apps in its scope.
2. Open DeviceSpoof, pick a device model or tap **Randomize All**, then adjust field switches and per-app settings as needed.
3. Tap **Save & Apply**.
4. **Force-stop the target app** and reopen it.

### Build

Requires JDK 17 and Android SDK 35:

```bash
gradle assembleDebug
```

The GitHub Actions workflow also builds and uploads `DeviceSpoof-debug` as an artifact.

### Known limitations

- Only Java/Kotlin-layer reads are hooked; native `/proc` and `/sys` reads and strong anti-hook detection are not covered.
- Google Play Services `FusedLocationProviderClient` and `TelephonyCallback` push updates cannot be intercepted.
- IMEI / IMSI / SIM values are only readable when the target app already has the required permissions.

## 日本語

**DeviceSpoof** は Xposed / LSPosed 用モジュールで、アプリごとに端末モデル、識別子、ネットワーク、通信事業者情報を別の端末のものに偽装できます。変更は選択した対象アプリにのみ適用され、システム本体は変更しません。

### 主な機能

- **機種ライブラリ**：20 ブランド・167 機種の実機フィンガープリントを収録。ブランドと機種の 2 段階選択とあいまい検索に対応。
- **GPS 位置情報の偽装と地図選択**：103 か国・地域の首都座標、オフライン地名データベース、Leaflet + OpenStreetMap の地図ピッカーを内蔵。
- **ワンクリックランダム生成**：機種、Android ID、IMEI（Luhn チェックディジット付き）、MEID、シリアル番号、Wi-Fi MAC / BSSID / SSID、Bluetooth MAC など。
- **国・地域プロファイル**：通信事業者コード・名称、MCC/MNC、IMSI、ICCID、電話番号、タイムゾーン、言語・地域を整合的に切り替え。
- **アプリごとの個別設定**：対象アプリは既定で共通設定を使用し、特定アプリのみ個別設定で上書き可能。いつでも既定設定に戻せます。
- **項目ごとの有効/無効スイッチ**：チェックされ、値が入力された項目のみ有効になります。
- **設定同期**：XSharedPreferences とモジュールの ContentProvider、および LSPosed Remote Preferences を使用。

### 使い方

1. LSPosed マネージャーで「DeviceSpoof」を有効にし、対象アプリを選択します。
2. アプリを開き、「機種を選択」または「すべてランダム」を押して設定を調整します。
3. 「保存して適用」をタップします。
4. 対象アプリを**強制停止**してから再度開きます。

### ビルド

JDK 17 と Android SDK 35 が必要です。`gradle assembleDebug` でビルドできます。GitHub Actions でも `DeviceSpoof-debug` を自動ビルドしてアーティファクトとしてアップロードします。

### 既知の制限

- Java/Kotlin 層からの読み取りのみをフック対象とし、ネイティブ層の `/proc`・`/sys` 読み取りや強力な反フック検出には対応しません。
- Google Play サービスの `FusedLocationProviderClient` と `TelephonyCallback` の通知は取得できません。
- IMEI / IMSI / SIM 関連の値は、対象アプリに必要な権限がある場合にのみ読み取れます。

## 한국어

**DeviceSpoof**는 Xposed / LSPosed 모듈로, 앱별로 기기 모델, 식별자, 네트워크 및 통신사 정보를 다른 기기처럼 위장할 수 있습니다. 변경 사항은 선택한 대상 앱에만 적용되며 시스템 자체는 수정하지 않습니다.

### 주요 기능

- **기기 모델 라이브러리**: 20개 브랜드, 167개 기기의 실제 지문 데이터 수록. 브랜드/모델 2단계 선택과 퍼지 검색 지원.
- **GPS 위치 위장 + 지도 선택**: 103개 국가/지역 수도 좌표, 오프라인 지명 데이터베이스, Leaflet + OpenStreetMap 지도 선택기 내장.
- **원클릭 랜덤**: 기기 모델, Android ID, IMEI(Luhn 검증 숫자 포함), MEID, 시리얼 번호, Wi-Fi MAC / BSSID / SSID, Bluetooth MAC 등.
- **국가/지역 프로필**: 통신사 코드/이름, MCC/MNC, IMSI, ICCID, 전화번호, 시간대, 언어/지역을 일관되게 설정.
- **앱별 개별 설정**: 모든 대상 앱은 기본 설정을 공유하며, 특정 앱만 별도 설정으로 덮어쓰거나 기본 설정으로 되돌릴 수 있습니다.
- **항목별 스위치**: 체크되어 있고 값이 입력된 항목만 적용됩니다.
- **설정 동기화**: XSharedPreferences, 모듈 ContentProvider, LSPosed Remote Preferences 사용.

### 사용 방법

1. LSPosed 관리자에서 DeviceSpoof를 활성화하고 대상 앱을 선택합니다.
2. DeviceSpoof를 열고 기기 모델을 선택하거나 전체 랜덤을 누른 뒤 설정을 조정합니다.
3. 저장 및 적용을 누릅니다.
4. 대상 앱을 **강제 종료**한 뒤 다시 실행합니다.

### 빌드

JDK 17과 Android SDK 35가 필요하며 `gradle assembleDebug`로 빌드합니다. GitHub Actions에서도 `DeviceSpoof-debug`를 자동 빌드해 아티팩트로 업로드합니다.

### 알려진 제한

- Java/Kotlin 계층의 읽기만 후킹하며, 네이티브 `/proc`·`/sys` 읽기와 강력한 안티 후킹 탐지는 지원하지 않습니다.
- Google Play 서비스의 `FusedLocationProviderClient`와 `TelephonyCallback` 푸시는 가로챌 수 없습니다.
- IMEI / IMSI / SIM 값은 대상 앱에 필요한 권한이 이미 있는 경우에만 읽을 수 있습니다.

## Deutsch

**DeviceSpoof** ist ein Xposed-/LSPosed-Modul, mit dem sich Gerätemodell, Kennungen, Netzwerk- und Anbieterdaten pro App in ein anderes Gerät umwandeln lassen. Änderungen gelten nur für ausgewählte Ziel-Apps; das System selbst wird nicht verändert.

### Funktionen

- **Gerätedatenbank**: 167 reale Geräte-Fingerprints von 20 Marken, zweistufige Marken-/Modellauswahl und Fuzzy-Suche.
- **GPS-Spoofing + Kartenauswahl**: 103 Länder-/Regionsprofile mit Hauptstadtkoordinaten, Offline-Ortsdatenbank und interaktiver Leaflet-/OpenStreetMap-Auswahl.
- **Ein-Klick-Zufallswerte**: Gerätemodell, Android ID, IMEI (mit Luhn-Prüfziffer), MEID, Seriennummer, Wi-Fi-MAC / BSSID / SSID, Bluetooth-MAC u. a.
- **Länder-/Regionsprofile**: Anbieter-Code/-Name, MCC/MNC, IMSI, ICCID, Telefonnummer, Zeitzone und Sprache/Locale bleiben konsistent.
- **Konfiguration pro App**: Ziel-Apps nutzen standardmäßig eine gemeinsame Konfiguration; einzelne Apps können sie überschreiben oder zur Standardkonfiguration zurückkehren.
- **Feldgenaue Schalter**: Nur aktivierte Felder mit Wert werden angewendet.
- **Konfigurationssynchronisierung**: XSharedPreferences, ContentProvider des Moduls und LSPosed Remote Preferences.

### Verwendung

1. DeviceSpoof im LSPosed-Manager aktivieren und die Ziel-Apps auswählen.
2. DeviceSpoof öffnen, ein Gerätemodell wählen oder **Alles zufällig** antippen und die Einstellungen anpassen.
3. Auf **Speichern und anwenden** tippen.
4. Die Ziel-App **erzwingen beenden** und neu starten.

### Build

Erfordert JDK 17 und Android SDK 35: `gradle assembleDebug`. GitHub Actions baut ebenfalls automatisch `DeviceSpoof-debug` und lädt es als Artifact hoch.

### Bekannte Einschränkungen

- Nur Lesezugriffe auf Java-/Kotlin-Ebene werden abgefangen; native `/proc`-/`/sys`-Zugriffe und starke Anti-Hook-Erkennung werden nicht abgedeckt.
- `FusedLocationProviderClient` und `TelephonyCallback`-Push-Updates von Google Play Services können nicht abgefangen werden.
- IMEI-/IMSI-/SIM-Werte sind nur lesbar, wenn die Ziel-App bereits über die nötigen Berechtigungen verfügt.

## Español

**DeviceSpoof** es un módulo Xposed / LSPosed que permite suplantar por aplicación el modelo del dispositivo, identificadores, red y operador como si fuera otro dispositivo. Los cambios solo se aplican a las apps seleccionadas y no modifican el sistema.

### Funciones

- **Biblioteca de dispositivos**: 167 huellas reales de 20 marcas, con selector de marca/modelo en dos niveles y búsqueda difusa.
- **Suplantación de GPS + mapa**: 103 perfiles de país/región con coordenadas de capital, base de lugares sin conexión y selector interactivo Leaflet + OpenStreetMap.
- **Aleatorio con un clic**: modelo, Android ID, IMEI (con dígito de control Luhn), MEID, número de serie, MAC / BSSID / SSID de Wi-Fi, MAC de Bluetooth y más.
- **Perfiles de país/región**: código y nombre de operador, MCC/MNC, IMSI, ICCID, teléfono, zona horaria e idioma/región coherentes.
- **Configuración por app**: todas las apps objetivo comparten la configuración predeterminada; cada app puede sobrescribirla o volver a la predeterminada.
- **Interruptores por campo**: solo se aplican los campos marcados y con valor.
- **Sincronización de configuración**: XSharedPreferences, ContentProvider del módulo y LSPosed Remote Preferences.

### Uso

1. Activa DeviceSpoof en LSPosed Manager y selecciona las apps objetivo.
2. Abre DeviceSpoof, elige un modelo o pulsa **Aleatorio total**, y ajusta los campos.
3. Pulsa **Guardar y aplicar**.
4. **Fuerza la detención** de la app objetivo y vuelve a abrirla.

### Compilación

Requiere JDK 17 y Android SDK 35: `gradle assembleDebug`. GitHub Actions también compila automáticamente `DeviceSpoof-debug` y lo sube como artefacto.

### Limitaciones conocidas

- Solo se interceptan lecturas en la capa Java/Kotlin; las lecturas nativas de `/proc`/`/sys` y la detección anti-hook fuerte no están cubiertas.
- No se pueden interceptar `FusedLocationProviderClient` ni las actualizaciones `TelephonyCallback` de Google Play Services.
- Los valores IMEI / IMSI / SIM solo son legibles si la app objetivo ya tiene los permisos necesarios.

## Français

**DeviceSpoof** est un module Xposed / LSPosed qui permet d'usurper, application par application, le modèle d'appareil, les identifiants, le réseau et l'opérateur afin de simuler un autre appareil. Les modifications ne s'appliquent qu'aux applications ciblées et ne modifient pas le système.

### Fonctionnalités

- **Bibliothèque d'appareils** : 167 empreintes réelles issues de 20 marques, avec sélection marque/modèle en deux niveaux et recherche floue.
- **Usurpation GPS + carte** : 103 profils pays/région avec coordonnées de capitale, base de lieux hors ligne et sélecteur interactif Leaflet + OpenStreetMap.
- **Aléatoire en un clic** : modèle, Android ID, IMEI (avec chiffre de contrôle Luhn), MEID, numéro de série, MAC / BSSID / SSID Wi-Fi, MAC Bluetooth, etc.
- **Profils pays/région** : code et nom d'opérateur, MCC/MNC, IMSI, ICCID, numéro de téléphone, fuseau horaire et langue/région cohérents.
- **Configuration par application** : les apps ciblées partagent la configuration par défaut ; chaque app peut la remplacer ou revenir à la valeur par défaut.
- **Interrupteurs par champ** : seuls les champs cochés et renseignés sont appliqués.
- **Synchronisation de configuration** : XSharedPreferences, ContentProvider du module et LSPosed Remote Preferences.

### Utilisation

1. Activez DeviceSpoof dans LSPosed Manager et sélectionnez les applications cibles.
2. Ouvrez DeviceSpoof, choisissez un modèle ou touchez **Tout randomiser**, puis ajustez les champs.
3. Touchez **Enregistrer et appliquer**.
4. **Forcez l'arrêt** de l'application cible puis rouvrez-la.

### Compilation

JDK 17 et Android SDK 35 requis : `gradle assembleDebug`. GitHub Actions compile aussi automatiquement `DeviceSpoof-debug` et le téléverse comme artefact.

### Limitations connues

- Seules les lectures dans la couche Java/Kotlin sont interceptées ; les lectures natives `/proc`/`/sys` et les détections anti-hook fortes ne sont pas couvertes.
- `FusedLocationProviderClient` et les mises à jour `TelephonyCallback` de Google Play Services ne peuvent pas être interceptés.
- Les valeurs IMEI / IMSI / SIM ne sont lisibles que si l'application cible dispose déjà des autorisations nécessaires.
