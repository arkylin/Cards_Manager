# 卡包 Cards Manager

一个本地优先的 Android 卡包 / 票夹应用：iOS 27 风格手风琴卡包、拍照与相册导入、条码展示、本地加密、应用锁、ZIP 备份恢复与明暗多风格主题。

## 功能

- 卡包：展开卡 230dp、折叠露边 64dp 的手风琴堆叠；Poster 式卡面；点击翻面。
- 条码：会员/支付类 Code 128，票务类二维码，使用 ZXing 本地生成。
- 导入：CameraX 拍照、系统 Photo Picker 选图；图片自动纠正方向并压缩。
- 安全：卡片与图片 AES-256-GCM 加密；DEK 由 Android Keystore 或 PBKDF2 派生密钥包裹。
- 锁：6 位 PIN 数字键盘、密码、3×3 手势、指纹；可设置自动锁定时间。
- 备份：导出明文 ZIP 或密码加密 ZIP（CMZ1），并从两种格式恢复；支持合并或整包替换，恢复图片会重新加密写入本地。
- 主题：跟随系统 / 浅色 / 深色；玻璃 / 极简 / 暖阳三种风格。
- 无网络权限：Manifest 中显式移除 `INTERNET` 与 `ACCESS_NETWORK_STATE`。

## 构建

需要 JDK 21 与 Android SDK（compileSdk 35）。

```bash
./gradlew :app:assembleDebug
```

Release 签名通过环境变量 `RELEASE_KEYSTORE_PATH`、`RELEASE_KEYSTORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD` 提供，或使用本地 `keystore.properties`（已忽略，不提交）。

## 发布

推送 `vMAJOR.MINOR.PATCH` 标签会触发 `.github/workflows/release.yml`：

1. 运行单元测试并构建签名 release APK。
2. 生成 APK 与 SHA256SUMS.txt。
3. 创建 GitHub Release。

`versionCode` 由语义版本计算，恒为 10 的倍数：

```
versionCode = MAJOR * 100000 + MINOR * 1000 + PATCH * 10
```

示例：`v1.0.0` → 100000，`v1.0.1` → 100010，`v1.1.0` → 101000。`MINOR`、`PATCH` 必须在 0–99；预发布标签不会被接受。

## 安全边界

- 应用私有目录中的卡片与图片均为密文；其他应用无法直接读取。
- 明文 ZIP 导出是显式操作，会提示其可被其他应用/电脑读取；需要保密时请使用加密导出。
- ZIP 导入会拒绝路径穿越、异常文件、重复数据和超出限制的图片；图片在落盘前重新加密。
- 忘记 PIN / 密码 / 手势后无法解密本地数据；指纹与导出是兜底。
- 当前仓库的 Release 为私有仓库资产；如需公开下载，可将仓库设为 public。

## 已知限制

- 手势与指纹解锁的完整真机流程需手动验收。
- 大于 128 MB 的备份容器或超过 256 MB 的解压内容不会被导入，以避免异常文件和内存风险。
