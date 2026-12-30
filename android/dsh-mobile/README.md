# DSH 移动端（Android）

这是 `dsh-mobile` 项目的 Android 客户端。它沿用当前 DSH 官方配对链路，把桌面端提供的 DSH 页面放进系统 WebView，手机上可以直接继续已有会话、查看输出、发送消息，并执行页面提供的文件上传等操作。

它不连接 OpenCode API；原仓库的 OpenCode Android/iOS 应用没有改动，仍可单独使用。

## 使用方式

1. 在电脑 DSH 桌面版安装 `dsh-mobile-pair` 插件，打开 **设置 → 手机配对**，点击 **开启远程访问**。
2. 等状态变为“已连接”后，在 Android 手机上安装 `app-debug.apk`。
3. **推荐：** 点 App 首页的 **扫码连接电脑**，扫描电脑“手机配对”页面上的二维码。若系统询问相机权限请允许；App 会直接加载二维码中的一次性登录链接。
   扫码页固定竖屏、使用后置摄像头，并移除了来回移动的红色扫描线；页面顶部和底部都有大号步骤提示，也可以直接点底部按钮返回手动输入公网地址。
4. **不能扫码时：** 把电脑页面显示的**公网地址**粘贴到“公网连接地址”并点击“连接”。页面顶部会出现引导条；在打开的 DSH 页面点击 **申请配对**，电脑“手机配对”页面会显示配对码；核对后点击 **允许**。
5. 不需要填写 DSH 页面里的“登录令牌或链接”——那是官方留给高级登录方式的入口；普通用户扫码，或手动地址后在网页点“申请配对”即可。
6. 登录后 App 只记住稳定的公网地址，不保存二维码里的一次性 `#` 票据；下次打开 App 可直接进入，直到 WebView 登录会话失效。右上角菜单可以刷新、用系统浏览器打开、修改地址或断开并清除地址。

也可以把任意指向 DSH 的链接分享给 App，或使用下面的深链：

```text
dshmobile://connect?url=<经过 URL 编码的 DSH 地址>
```

配对和远程访问的实际生成逻辑在 DSH 插件端，本 App 不包含账号、密钥或付费转发服务。

## 页面黑屏或白屏

- DSH Web UI 使用较新的浏览器 API，而 App 的页面由手机自带的 Android System WebView 渲染。App 会在页面脚本运行前注入兼容层，补上 `Promise.withResolvers`、`AbortSignal.any`、`URL.canParse`、`structuredClone`、`Intl.Segmenter`、`WeakRef`、`String.prototype.toWellFormed`、`replaceAll` 和 Set 的新方法等接口。
- 部分厂商 WebView 在深色模式下会把本来就使用深色主题的页面再次“强制暗化”，或者在 Chromium 114 及更早版本的硬件合成层上把文字画成黑色。App 已关闭 WebView 的算法暗化；检测到 WebView 主版本低于 120 时改用软件渲染，优先保证页面能显示。
- 每次开始加载页面后，App 都会独立启动 12 秒看门狗，不依赖 `onPageFinished` 回调；如果页面没有**可见文字内容**，会显示具体错误和“重试 / 更换地址 / 用系统浏览器打开”，不再只显示黑屏。这个判断能识别“DOM 有文字但被样式隐藏”的情况。
- 已确认部分国产 WebView（例如 vivo Android 14 的 WebView 116）会把 `100dvh`/`vh` 解析为 0，使 DSH 的 `html`、`body` 和根节点高度都变成 0，看起来就是黑屏。兼容层会用 `window.innerHeight` 同步设置根节点高度，并在屏幕尺寸变化时更新。
- 右上角菜单新增 **配对说明**，会直接给出扫码和手动配对步骤；**页面诊断** 会显示 WebView 版本、页面尺寸、背景色、文字取样和最近的脚本错误，可随时截图反馈。“用系统浏览器打开”会去掉一次性登录票据，只打开稳定的公网地址，避免过期二维码让浏览器停在“登录令牌无效”页面。
- 如果仍然失败，请先在手机应用商店或系统设置中更新 **Android System WebView**（或 Chrome），再重新打开 App。也可以点错误页上的 **用系统浏览器打开** 验证账号和网络是否正常。
- 把错误页上的英文报错文字截图发来，就能定位到具体的浏览器能力。

## 功能与边界

- 支持 HTTPS 远程地址，以及 `localhost`、回环地址、RFC1918 私网和 `::1` 的 HTTP 地址；DNS 主机默认要求 HTTPS。
- WebView 开启 JavaScript、DOM Storage、Cookie、文件上传（含一次选择多个文件）、网页下载、JavaScript 弹窗、页内返回和出错重试。
- 只在 WebView 内继续浏览 DSH 同源页面；其它网站以及 `mailto:`、`tel:` 链接交给系统处理。
- 首页优先提供扫码入口，扫描结果只接受合法的 `https://` 地址（本机和私网可用 HTTP）；相机权限被拒绝时仍可手动输入地址。
- 记住的是稳定的 DSH 公网地址（保留隧道入口路径，去掉查询参数和 `#` 登录票据），请仅在自己的手机上使用；应用关闭了系统备份。
- 这是 Android 13（API 33）及以上版本的轻量壳，不替代原生 OpenCode 客户端，也没有修改原项目的 Compose 页面。
- 手机上看到的是 DSH Web UI 的响应式页面；它的手机布局、滚动和交互仍由桌面 DSH 版本决定。

## 构建

要求：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0（Gradle 构建时还需要本机可用的 34 组件与 Platform-Tools）。

```powershell
$env:JAVA_HOME = 'D:\install_tool\Program Files\Java\jdk-17'
$env:ANDROID_HOME = 'D:\work_down\Personnel\Project\dsh-mobile\.tools'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

正式发布包使用独立的 release 密钥签名，签名信息从根目录的 `release.properties` 读取（该文件和 `.jks` 密钥库都不提交到 Git；缺失时只生成未签名包）：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
```

调试包位于：

```text
app\build\outputs\apk\debug\app-debug.apk
```

正式包位于：

```text
app\build\outputs\apk\release\app-release.apk
```

请同时备份 `release.properties` 和它指向的 `.jks` 文件；后续版本必须使用同一密钥签名，否则无法覆盖安装。正式包与调试包签名不同，首次安装正式包前需要卸载调试版。

签名配置由工程根目录的 `release.properties` 提供，`app/build.gradle.kts` 读取其中的 `storeFile`、`storePassword`、`keyAlias`、`keyPassword` 生成 release 签名配置；也可以直接写证书文件路径。该文件与 `.jks` 密钥库不提交 Git，适合本地保留或由 CI 注入；缺少配置时 release 构建为未签名包，不能直接发布。

首次构建需要下载 Gradle 8.10 和 Android 依赖；当前网络环境直接访问 `services.gradle.org` 会超时，可先通过可访问的镜像下载 Gradle 8.10，再放入 Gradle wrapper 缓存目录。

## 验证

`ConnectionUrlTest` 覆盖地址规范化、二维码 `#` 登录票据保留、稳定地址持久化、私网 HTTP 白名单、拒绝非法地址，以及深链/分享文本解析：

```text
ConnectionUrlTest: 7 tests, 0 failures, 0 errors
```

当前环境没有连接 Android 真机或模拟器，所以已完成编译、JVM 单元测试和 WebView 兼容层的 Node 行为测试，部署到真机后的最终效果仍需安装新版 APK 验证。
