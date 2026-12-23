# Coffee IN

记录每杯饮品中的咖啡因，查看过去 24 小时的摄入总量、预计浓度变化和睡前残留量。

**[下载 Coffee IN 1.0.0 · Android APK](https://github.com/chenxi823/Coffee-IN/releases/download/v1.0.0/Coffee-IN-1.0.0.apk)**　|　[备用下载](https://github.com/chenxi823/Coffee-IN/raw/refs/heads/main/Coffee-IN-1.0.0.apk)　|　[查看源码](https://github.com/chenxi823/Coffee-IN/tree/build-one)

适用于 Android 8.0 及以上系统。安装包约 11.2 MiB，包含 ARM 和 x86 的 32 位、64 位版本。

## 安装与使用

1. 在 Android 设备上下载并打开 APK，按系统提示安装。如果下载了整个 `main` 分支的 ZIP，先解压，再打开里面的 APK。
2. 首次打开时，进入「我的」，将示例档案中的身体数据和目标入睡时间改为自己的设置。
3. 点「记录摄入」，选择饮品或手动填写咖啡因含量。调整时间和吸收速度后，可在保存前预览影响。
4. 在「总览」查看估算曲线，在「记录」中修改或删除已有条目。

如果设备中已有签名不同的同名应用，Android 会阻止覆盖安装。卸载会清除本地数据，请先保存需要保留的记录。

## 数据与估算

摄入记录和个人设置保存在设备上。应用未申请联网权限，Android 系统仍可能根据设备的备份设置备份或迁移数据。曲线和提示来自模型估算，仅供日常记录参考，不能用于医疗决策。

## 版本与校验

- 包名为 `com.coffeein.app`，版本为 `1.0.0`，版本号为 `1`。
- [SHA-256 校验文件](SHA256SUMS) 可用于核对下载的 APK。
- [对应源码与构建说明](https://github.com/chenxi823/Coffee-IN/tree/2ee17635e048d5fad15752c388e386d4502af56f) · [所有发布版本](https://github.com/chenxi823/Coffee-IN/releases)

下载文件的 SHA-256 应为

```text
cdc00ea70eb8ae21213c8f4a0961bcc38964fedb4e8a182f5b97f3f2451bb8a6
```
