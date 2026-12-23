# Coffee IN · Android 源码

[下载 Android 安装包](https://github.com/chenxi823/Coffee-IN/releases/latest) · [安装说明](https://github.com/chenxi823/Coffee-IN/tree/main)

Coffee IN 用于记录咖啡因摄入，展示滚动 24 小时总量、预计浓度曲线和睡前残留量。初次启动使用示例档案，可在“我的”中调整。估算结果仅供参考。

## 本地构建

需要 JDK 17 和 Android SDK Platform 35。可以用 Android Studio 打开 `build-one` 分支的项目并同步 Gradle，也可以设置好 `ANDROID_HOME` 后在命令行下载并构建。

```sh
git clone --branch build-one --single-branch https://github.com/chenxi823/Coffee-IN.git
cd Coffee-IN
./gradlew :app:assembleDebug
```

Windows PowerShell 下将 `./gradlew` 换成 `.\gradlew.bat`。首次构建需要联网下载 Gradle 和依赖。调试包生成在 `app/build/outputs/apk/debug/app-debug.apk`，支持 Android 8.0 及以上系统。

| 任务 | Gradle 命令 |
| --- | --- |
| 单元测试 | `./gradlew :app:testDebugUnitTest` |
| 静态检查 | `./gradlew :app:lintDebug` |
| 设备测试 | `./gradlew :app:connectedDebugAndroidTest` |
| 生成未签名的发布包 | `./gradlew :app:assembleRelease` |

设备测试建议使用空白模拟器。测试运行器使用内存数据库和独立的偏好设置。发布包需要自行签名后才能安装，签名材料和本机 SDK 路径均不随源码分发。

## 代码结构

应用代码位于 [app/src/main/java/com/coffeein/app](app/src/main/java/com/coffeein/app)。

- `data` 使用 Room 保存摄入记录，使用 DataStore 保存档案与偏好。
- `domain` 包含吸收与消除模型、曲线采样、滚动统计和摄入预览。
- `ui` 使用 Jetpack Compose 实现总览、记录、录入面板与设置。
- [单元测试](app/src/test) 覆盖模型、时间窗口和显示逻辑。[设备测试](app/src/androidTest) 覆盖界面流程与数据读写。

应用没有申请联网权限。Android 系统备份已启用，记录和档案可能随设备设置被备份或迁移。
