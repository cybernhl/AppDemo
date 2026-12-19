# ConnectBot AppDemo（connectbot branch）

ConnectBot 跨平台版的 **demo 宿主殼**。這個 branch 只有 app 入口，
實際 UI 與通訊邏輯全在
[cybernhl/connectcmpbot_rust](https://github.com/cybernhl/connectcmpbot_rust)：
`shared`（`org.connectbot.*`，Compose terminal UI）與
`shared-communication`（`idv.neo.communication`，通訊層）。

最終形態：app 由這個 branch 的 GitHub Actions 產生；
connectcmpbot_rust 經 JitPack 發布成 library，本殼 depend JitPack 座標，
其他 app/library 也可直接 depend 使用。

## 結構

- `androidApp/`：Android 入口（applicationId `org.connectbot`，debug 加 `.debug`）。
  `MainActivity` 只做 `setAppContext()` 初始化並掛 shared 的 `App()`。
- `desktopApp/`：Desktop 入口（packageName `org.connectbot`、
  mainClass `org.connectbot.MainKt`），開視窗掛 `App()`。
- `iosApp/`：iOS 入口殼（bundle id `org.connectbot.app`）。
  **未完成**：shared 的 iOS target 階段 2 才開（russh 走 Kotlin/Native
  cinterop 接 Rust staticlib C ABI），目前編不起來、未納入 CI。

程式路徑：HostList → Console → 通訊層（目前 FakeTransport echo，
階段 2 換 russh 真連線）。

## 依賴方式（過渡 → 最終）

目前（第二批嫁接驗證）：`settings.gradle.kts` 以 project 依賴接
connectcmpbot_rust 原始碼的 `:shared` / `:shared-communication`，
尋找順序為環境變數 `CONNECTCMP_ROOT`、`./connectcmpbot_rust`
（CI checkout 位置）、`../connectcmpbot_rust`（本機同層目錄）。

最終：打 `0.0.A` tag 驗證 JitPack 後改為

```kotlin
implementation("com.github.cybernhl.connectcmpbot_rust:shared:0.0.A")
```

並移除 settings 的外部 project include 與 workflow 的
checkout connectcmpbot_rust 步驟。

## 建置

本機需同層放 connectcmpbot_rust（或設 `CONNECTCMP_ROOT`）：

```bash
./gradlew :androidApp:assembleDebug   # Android debug APK（org.connectbot.debug）
./gradlew :desktopApp:run             # Desktop 執行
./gradlew :desktopApp:compileKotlin   # Desktop 編譯驗證（CI 用）
```

CI：`.github/workflows/build-app.yml`，push 到 `connectbot` branch 觸發，
公開 https checkout connectcmpbot_rust，編 Android APK（artifact
`connectbot-debug-apk`）與 Desktop compileKotlin。

## 未驗證清單

- 實機/模擬器實際執行（HostList → Console → FakeTransport echo 的畫面流程）。
- iOS 殼編譯與執行（等階段 2 開 iOS target）。
- Desktop 輸入焦點細節（特殊鍵/中文/焦點切換；ref 有修法，階段 2 測細）。
- JitPack 實際建置與 depend 座標（差打 `0.0.A` tag）。
