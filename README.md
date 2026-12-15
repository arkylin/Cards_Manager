# 卡包 Cards Manager

一个本地优先的 Android 卡包 / 票夹应用：iOS 风格的卡片堆叠卡包、拍照自动裁切与离线 OCR、条码展示、本地加密、指纹优先应用锁、ZIP 备份恢复与明暗多风格主题。

## 功能

- 卡包：按 1.586 银行卡比例显示，顶部对齐；默认「卡片堆叠」——未置顶的卡只露上方 100dp 的**真实卡面切片**（照片或配色，照片卡带名称标签），下一张压住上一张 16dp 形成层叠；只有置顶的那张完整展开，6 张卡也在一屏内，不用滚很久；轻点切片即置顶（置顶后可左右翻转、可下拉切下一张），再点收起；任意堆叠的卡（含展开的那张）都能长按直接拖动排序；卡面右上角有放大镜按钮，点它直接看完整照片，铅笔进编辑，长按不再触发大图；切片高度可在设置里选 80 / 100 / 120dp（默认 100dp），卡片多时调小更省纵向空间；可在设置中关闭堆叠改为平铺。
- 卡面显示：设置里「卡面」可选**卡面照片**或**只显示配色**；选配色后卡片只画主题渐变并显示名称、类别与卡号（不再解码照片），照片仍可在卡片大图里查看。
- 排序：每张卡片有数字排序值（编辑页「排序」，越小越靠前，值相同时按名称拼音）；也能在卡堆里长按卡片直接拖动，拖动中被拖卡经过其它卡片时它们会实时让位（穿插动画），松手后按新顺序重新编号并写回本机。
- 条码：可选自动、Code 128 或二维码，选择随卡片保存；会员/支付类默认 Code 128，票务类默认二维码，使用 ZXing 本地生成；滑到背面查看条码，无卡号时优先展示背面照片。
- 导入：CameraX 拍照（实时卡片边框提示、四点透视裁切、可手动拖动、裁切页双指缩放精调）与系统 Photo Picker；保留拍摄原图与归一化裁切坐标，卡面按坐标无损显示。
- 编辑：卡面正反面预览在顶部，可左右滑动、点缩略图全屏查看与切换原图；全屏预览里左右滑动直接 3D 翻到另一面——一次连续的 0°→180° 旋转，越过侧立那一刻才换图，所以中途不停顿也不会看到镜像（缩放后单指改为拖动图片），顶部另有正面/背面与裁切后/原图两组切换；拍摄/相册/裁切/识别控件位于卡面下方；底部保留复制卡号与删除卡片。
- 识别：内置中文 ML Kit 模型离线识别卡号、有效期与名称；结果以候选列表呈现，由用户点选填入，不上传图片或文字。
- 安全：卡片与图片 AES-256-GCM 加密；DEK 由 Android Keystore 或 PBKDF2 派生密钥包裹。
- 锁：6 位 PIN 数字键盘、密码、3×3 手势、指纹；启用指纹后进入应用自动弹出指纹提示，取消或失败回退凭据；可设置自动锁定时间。
- 备份：导出明文 ZIP 或密码加密 ZIP（CMZ1），并从两种格式恢复；`cards.json` 保存裁切坐标与排序值，图片目录保存未裁切原图；支持合并或整包替换。
- 主题与图标：默认浅色；跟随系统 / 浅色 / 深色；经典 / 极简 / 暖调三种风格。桌面图标、锁定页图标与应用启动闪屏共用同一套风格资源，切换后应用内立即生效，桌面图标由启动器在退出应用后刷新。应用级图标（`<application android:icon>`）安装后不能改，系统界面（指纹弹窗、最近任务、应用信息）读的就是它，因此固定为中性配色，不会和所选风格撞色。启动闪屏的底色跟随明暗模式（`values-night`），深色模式冷启动不会先闪一屏白。状态栏沉浸：根布局只保留系统导航栏内边距，各页面自己处理状态栏——浅色页内容从状态栏下方开始、图标保持深色；相机、裁切、扫码等深色全屏页把画面铺到状态栏底下并把系统栏图标翻成浅色，不再出现顶部浅色色带；卡片大图预览叠在根布局最上层而不是 Dialog（Dialog 的窗口会被系统栏内缩），黑底同样铺满状态栏与导航栏。
- 更新：内置 OTA 检测，读取 GitHub Release 最新的 `v*` 标签与 APK 资源；默认使用 gh-proxy 加速源，可在设置里切换（GitHub 官方 / gh-proxy 加速 / 自定义 JSON 地址），支持启动时静默检测、下载进度与交给系统安装器；「打开发布页」一键在浏览器跳到最新 Release（gh-proxy 源下同样走代理），OTA 取不到版本时手动下载。卡片数据不参与上传，网络仅用于检测和下载安装包。

## 截图

| 卡包（卡面切片堆叠） | 条码展示 | 验证码 |
| --- | --- | --- |
| <img src="screenshots/home.png" width="220" alt="卡包首页：未置顶只剩卡面切片"> | <img src="screenshots/flip-barcode.png" width="220" alt="卡面背面与条码"> | <img src="screenshots/otp.png" width="220" alt="本机生成 TOTP 验证码"> |

| 裁切放大镜 | 设置与更新源 |
| --- | --- |
| <img src="screenshots/crop-loupe.png" width="220" alt="裁切页拖动角点时的放大镜"> | <img src="screenshots/settings.png" width="220" alt="设置页数据与更新源"> |

| 置顶后完整展开 | 排序设置 |
| --- | --- |
| <img src="screenshots/card-expanded.png" width="220" alt="置顶后的完整卡面"> | <img src="screenshots/sort-order.png" width="220" alt="编辑页里的排序字段"> |

| 完整照片预览（左右滑动翻面） |
| --- |
| <img src="screenshots/viewer.png" width="220" alt="放大镜打开的完整照片预览"> |

截图取自模拟器（1280×2856，等比缩放到宽 420），卡面与账号均为示例数据。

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
4. 清理旧 Release（见下）。

Release **只保留最近 3 个**：`.github/workflows/release-expiry.yml` 每天清理一次，`release.yml` 发布后也会立即清理一次；只删 Release 与附件，不改 git tag。发布时的 Actions artifact 保留 3 天（`retention-days: 3`）。

`versionCode` 由语义版本计算，恒为 10 的倍数：

```
versionCode = MAJOR * 100000 + MINOR * 1000 + PATCH * 10
```

示例：`v1.0.0` → 100000，`v1.0.1` → 100010，`v1.1.0` → 101000。`MINOR`、`PATCH` 必须在 0–99；预发布标签不会被接受。

## 安全边界

- 应用私有目录中的卡片与图片均为密文；其他应用无法直接读取。
- 明文 ZIP 导出是显式操作，会提示其可被其他应用/电脑读取；需要保密时请使用加密导出。
- ZIP 导入会拒绝路径穿越、异常文件、重复数据和超出限制的图片；图片在落盘前重新加密。条目名里的反斜杠会按目录分隔符处理（Windows 打包工具常见），备份里确有图片缺失时不清理本机原图。
- 忘记 PIN / 密码 / 手势后无法解密本地数据；指纹与导出是兜底。
- 网络权限（`INTERNET` / `ACCESS_NETWORK_STATE`）只用于版本检测与下载安装包，卡片、图片与备份不会上传；请求仅访问更新源地址。
- 更新安装需要 `REQUEST_INSTALL_PACKAGES`，首次安装会由系统引导到「允许安装未知应用」；APK 经 FileProvider 临时授权给系统安装器，不会暴露应用私有目录。
- 仓库为 public，Release 可匿名读取，OTA 才能工作；改回私有会让 GitHub 与镜像源都读不到发布信息。

## OTA 更新

检测逻辑在 `app/src/main/java/com/cardsmanager/app/update/`：

- `UpdateChecker`：读取 `releases/latest`，解析 `tag_name` 与 `.apk` 资源，按 `MAJOR*100000 + MINOR*1000 + PATCH*10` 换算 versionCode，与已安装版本比较；draft / prerelease / 无 APK 的版本会被忽略。
- `ApkInstaller`：下载到 `cacheDir`，经 `FileProvider`（authority `{applicationId}.updates`）交给系统安装器；安装前检查未知来源权限。
- `UpdateChecker.releasePageUrl`：设置里的「打开发布页」用它拼出最新 Release 网页地址，gh-proxy 源下自动加代理前缀。
- 四个设置项：更新源、自定义地址、启动时检查、忽略某版本（`SettingsStore`）。

更新源（默认 gh-proxy 加速）：

| 源 | 说明 |
| --- | --- |
| GitHub 官方 | 直连 `api.github.com`，海外网络适用；未认证请求有速率限制（403 时换源） |
| gh-proxy 加速 | `https://gh-proxy.com/<原地址>`，检测与下载都走第三方代理，国内实测可用 |
| 自定义地址 | 自填返回 GitHub Release JSON 结构的地址 |

`app/src/debug/AndroidManifest.xml` 只在 debug 构建放开明文 HTTP，用于本地清单调试；release 包不含该设置。

## 已知限制

- 相机边框识别在低对比、复杂背景或非卡片场景可能退化为手动裁切；建议拍摄后检查四角。
- OCR 结果需要人工确认，低清晰度、反光或遮挡会降低识别率。
- 指纹与相机依赖设备能力；桌面图标切换后由启动器刷新，真机与部分厂商 ROM 可能延迟显示或需要重启启动器。
- 指纹/权限等系统弹窗里的小图标取自应用级图标，安装后不可改，所以固定为中性配色，不随风格变化。
- OTA 依赖 GitHub 或第三方代理可达；接口被限流（HTTP 403）或代理失效时换源或直接用「打开发布页」手动下载。第三方代理偶尔会把安装包截断，下载完成后会按 `Content-Length` 校验字节数，不完整会提示重试而不是把半截包交给安装器。
- 大于 128 MB 的备份容器或超过 256 MB 的解压内容不会被导入，以避免异常文件和内存风险。
