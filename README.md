# 卡包 Cards Manager

一个本地优先的 Android 卡包 / 票夹应用：经典 iOS 分组风格手风琴卡包、拍照自动裁切与离线 OCR、条码展示、本地加密、指纹优先应用锁、ZIP 备份恢复与明暗多风格主题。

## 功能

- 卡包：展开卡 230dp、折叠露边 64dp 的手风琴堆叠；卡面翻面；默认浅色与瓷白卡面；照片卡面可查看大图，切换裁切后/原图并双指缩放。
- 条码：会员/支付类 Code 128，票务类二维码，使用 ZXing 本地生成。
- 导入：CameraX 拍照（实时卡片边框提示、四点透视裁切、可手动拖动）与系统 Photo Picker；保留拍摄原图与归一化裁切坐标，卡面按坐标无损显示。
- 识别：内置中文 ML Kit 模型离线识别卡号、有效期与名称；结果以候选列表呈现，由用户点选填入，不上传图片或文字。
- 安全：卡片与图片 AES-256-GCM 加密；DEK 由 Android Keystore 或 PBKDF2 派生密钥包裹。
- 锁：6 位 PIN 数字键盘、密码、3×3 手势、指纹；启用指纹后进入应用自动弹出指纹提示，取消或失败回退凭据；可设置自动锁定时间。
- 备份：导出明文 ZIP 或密码加密 ZIP（CMZ1），并从两种格式恢复；`cards.json` 保存裁切坐标，图片目录保存未裁切原图；支持合并或整包替换。
- 主题与图标：默认浅色；跟随系统 / 浅色 / 深色；经典 / 极简 / 暖调三种风格，桌面图标随风格切换（退出应用后生效）。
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

- 相机边框识别在低对比、复杂背景或非卡片场景可能退化为手动裁切；建议拍摄后检查四角。
- OCR 结果需要人工确认，低清晰度、反光或遮挡会降低识别率。
- 指纹、相机与桌面图标刷新依赖设备/启动器，真机与不同厂商 ROM 仍需手动验收。
- 大于 128 MB 的备份容器或超过 256 MB 的解压内容不会被导入，以避免异常文件和内存风险。
