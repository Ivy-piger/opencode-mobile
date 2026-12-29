# DSH 移动端（Android）

这是 `dsh-mobile` 项目的 Android 客户端。它沿用当前 DSH 官方配对链路，把桌面端提供的 DSH 页面放进系统 WebView，手机上可以直接继续已有会话、查看输出、发送消息，并执行页面提供的文件上传等操作。

它不连接 OpenCode API；原仓库的 OpenCode Android/iOS 应用没有改动，仍可单独使用。

## 使用方式

1. 在电脑上按 `dsh-mobile-pair` 插件 README 将其安装到 DSH Web profile，并使用 `dsh-mobile-web` 启动 Web 服务。
2. 在 DSH Web UI 打开设置中的「手机配对」，点击「打开远程连接（生成二维码）」，再在官方「配对」页面点击「配对设备」生成链接或二维码。
3. 在 Android 手机上安装 `app-debug.apk`。
4. 用手机扫描官方二维码并打开配对链接（如果系统提示，选择用「DSH 移动端」打开）；也可以复制配对链接里的 `https://` 地址，在 App 首页粘贴。
5. 首次连接后 App 会记住这个地址；之后打开 App 可直接进入。右上角菜单可以刷新、用系统浏览器打开、修改地址或断开并清除地址。

也可以把任意指向 DSH 的链接分享给 App，或使用下面的深链：

```text
dshmobile://connect?url=<经过 URL 编码的 DSH 地址>
```

配对和远程访问的实际生成逻辑在 DSH 插件端，本 App 不包含账号、密钥或付费转发服务。

## 功能与边界

- 支持 HTTPS 远程地址，以及 `localhost`、回环地址、RFC1918 私网和 `::1` 的 HTTP 地址；DNS 主机默认要求 HTTPS。
- WebView 开启 JavaScript、DOM Storage、Cookie、文件上传（含一次选择多个文件）、网页下载、JavaScript 弹窗、页内返回和出错重试。
- 只在 WebView 内继续浏览 DSH 同源页面；其它网站以及 `mailto:`、`tel:` 链接交给系统处理。
- 记住的是 DSH 地址，它可能包含隧道入口路径，请仅在自己的手机上使用；应用关闭了系统备份。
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

调试包位于：

```text
app\build\outputs\apk\debug\app-debug.apk
```

首次构建需要下载 Gradle 8.10 和 Android 依赖；当前网络环境直接访问 `services.gradle.org` 会超时，可先通过可访问的镜像下载 Gradle 8.10，再放入 Gradle wrapper 缓存目录。

## 验证

`ConnectionUrlTest` 覆盖地址规范化、私网 HTTP 白名单、拒绝非法地址，以及深链/分享文本解析：

```text
ConnectionUrlTest: 5 tests, 0 failures, 0 errors
```

当前环境没有连接 Android 真机或模拟器，所以已完成编译和 JVM 单元测试，尚未在真实手机上做安装、扫码和远程会话的端到端测试。
