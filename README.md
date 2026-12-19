# ConnectBot AppDemo（connectbot branch）

ConnectBot 跨平台版的 **demo 宿主殼**。這個 branch 只有 app 入口，
實際 UI 與通訊邏輯全在
[cybernhl/connectcmpbot_rust](https://github.com/cybernhl/connectcmpbot_rust)：
`shared`（`org.connectbot.*`，Compose terminal UI）與
`shared-communication`（`idv.neo.communication`，通訊層）。

app 由這個 branch 的 GitHub Actions 產生；connectcmpbot_rust 經
JitPack 發布成 library，本殼 depend JitPack 座標，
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

## 依賴方式

settings 已含 JitPack repo，app 模組直接 depend：

```kotlin
implementation("com.github.cybernhl.connectcmpbot_rust:shared:0.0.K")
```

KMP metadata 依平台解析 variant：Android 取 `shared-android` aar、
Desktop/JVM 取 `shared-jvm` jar；`shared-communication` 為傳遞依賴，
也可單獨 depend：

```kotlin
implementation("com.github.cybernhl.connectcmpbot_rust:shared-communication:0.0.K")
```

## 建置

不需 library 原始碼，JitPack 會提供 artifact：

```bash
./gradlew :androidApp:assembleDebug   # Android debug APK（org.connectbot.debug）
./gradlew :desktopApp:run             # Desktop 執行
./gradlew :desktopApp:compileKotlin   # Desktop 編譯驗證（CI 用）
```

CI：`.github/workflows/build-app.yml`，push 到 `connectbot` branch 觸發，
編 Android APK（artifact `connectbot-debug-apk`）與 Desktop compileKotlin。

## 終端機實作狀態

- Android：真 termlib（`org.connectbot:termlib:0.4.0`，libvterm native），
  經 shared 的 common 抽象（`org.connectbot.terminal.ui`）接上，
  含 OSC 9;4 進度回報。工具鏈：Kotlin 2.4.21、AGP 9.1.0、compileSdk 37.1。
- Desktop/JVM：純文字 fallback（累積文字 + 鍵盤轉送），真終端機渲染
  待移植（上游 termlib 只有 Android artifact、無 KMP variant）。
- 通訊：FakeTransport echo，真 SSH 未接（下一批 russh）。

## 未驗證清單

- 實機/模擬器實際渲染與輸入（真 termlib 只驗編譯與 APK 產出；
  HostList → Console → FakeTransport echo 的畫面流程未實跑）。
- iOS 殼編譯與執行（等開 iOS target + russh cinterop）。
- Desktop 輸入焦點細節（特殊鍵/中文/焦點切換）與打包（只 compileKotlin）。
- 真 SSH 連線（目前 FakeTransport echo，下一批接 russh）。
