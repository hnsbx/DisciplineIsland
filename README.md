# 自律岛（Discipline Island）

Android 原生应用第一阶段工程。版本：0.1.1。

## 当前实现
- Kotlin + Jetpack Compose 深色主界面
- Android 系统悬浮窗权限引导
- 前台服务托管悬浮时钟
- 悬浮窗拖动、右下角区域缩放、双击折叠/展开
- 背景色、文字色、透明度、字号和字体族设置
- 外观设置通过 SharedPreferences 持久化，并由运行中的服务监听同步
- 悬浮窗位置和尺寸持久化
- Android 13+ 通知权限请求

## 环境
- Android Studio 稳定版
- JDK 17
- Android SDK Platform 36
- Android Gradle Plugin 8.13.2
- Kotlin 2.2.20
- minSdk 24 / targetSdk 35

## 导入与运行
1. 解压项目。
2. Android Studio 选择 Open，打开项目根目录 `DisciplineIsland`。
3. 等待 Gradle Sync，按提示安装 Android SDK Platform 36。
4. 启动 MuMu Android 12 模拟器，并在 Android Studio 设备列表中确认其已连接。
5. 运行 `app`。
6. 首次运行点击“开启悬浮窗”，在系统设置页授予“显示在其他应用上层”权限，再返回应用并再次点击开启。

## 操作
- 拖动悬浮窗主体：移动位置。
- 拖动右下角约 30dp 区域：调整尺寸。
- 快速双击悬浮窗：折叠为圆点；再次双击展开。
- 在主界面修改外观：运行中的悬浮窗自动同步。
- 点击关闭：停止前台服务并移除悬浮窗。

## 构建
Android Studio：Build > Make Project，或在项目根目录执行：

```bash
./gradlew :app:assembleDebug
```

当前压缩包没有包含 Gradle Wrapper JAR。Android Studio 可使用本机配置的 Gradle；也可以在已安装 Gradle 的环境中运行 `gradle wrapper` 生成 Wrapper。

## 兼容性说明
- Android 7.0（API 24）为最低版本；Android 8.0+ 使用 `TYPE_APPLICATION_OVERLAY`。
- Android 13+ 会请求通知权限。用户拒绝通知权限时，系统对前台服务通知的展示方式可能不同，但不等同于悬浮窗权限。
- Android 14+ 的 `specialUse` 前台服务类型有额外声明要求；正式发布前应按目标分发渠道复核政策。
- 模拟器和不同厂商系统的悬浮窗、前台服务、后台限制可能不同，必须在真实设备复测。
- 当前尚未实现 Room、任务打卡、专注计时、使用时长统计等后续模块。

## GitHub Actions 云端构建

仓库包含 `.github/workflows/android-ci.yml`。推送到 `main`/`master`、创建 Pull Request 或在 Actions 页面手动运行 `Android CI`，都会在 GitHub-hosted Ubuntu runner 上：

1. 安装 Temurin JDK 17。
2. 配置 Gradle 8.13。
3. 安装 Android SDK Platform 36 和 Build Tools 36.0.0。
4. 生成 Gradle Wrapper。
5. 执行 `:app:assembleDebug`。
6. 将 `app-debug.apk` 上传为名为 `discipline-island-debug-apk` 的 Actions artifact（保留 14 天）。

注意：此工作流需要先将项目推送到 GitHub 仓库。当前源码包未包含 Wrapper JAR；工作流会在云端 runner 中生成 Wrapper 后构建。
