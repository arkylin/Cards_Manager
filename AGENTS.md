# Cards_Manager 项目规则

## 构建与测试

- JDK 21 + Android SDK（compileSdk 35）：`./gradlew :app:assembleDebug`。
- 单元测试：`./gradlew :app:testDebugUnitTest`，改动检测、几何、编解码逻辑后必须跑。
- 本机 Gradle 全局代理端口写在 `C:\Users\i\.gradle\gradle.properties`（当前 `127.0.0.1:20000`）。若构建报插件/依赖无法解析，先用该端口验证代理可用，再看是否需要把 `repo.maven.apache.org` 换成 `repo1.maven.org` 或阿里云镜像（仅本次构建用临时 init 脚本，不要改项目里的 `settings.gradle.kts`）。

## 测试一律用 Android 模拟器

- **每次改动后的功能验证，直接用本机 AVD 跑，不要等真机。**
  - 启动：`emulator -avd Pixel_9_Pro -no-boot-anim -gpu host`
  - 设备号：`emulator-5554`（1280×2856，density 3.0）
  - 装包：`adb -s emulator-5554 install -r app/build/outputs/apk/release/app-release.apk`
- 模拟器上装过 debug 签名的旧包时，要先 `adb uninstall com.cardsmanager.app`，否则 release 包会因签名不一致装不上（会丢模拟器里的测试数据，提前想清楚）。
- **模拟器不渲染 `rotationY` 的 3D 透视**：翻转类改动在模拟器上只能验证交互（跟手、阈值、翻面、内容切换），透视角观感必须在真机确认。
- 抓动画中间态的办法（模拟器截屏很慢，直接截会拿到稳定态）：
  1. `adb shell settings put global animator_duration_scale 10` 放慢动画；
  2. 设备端连拍 `for i in $(seq 1 40); do screencap -p /sdcard/x$i.png; done`；
  3. 同时 `adb shell input swipe ...` 触发手势；
  4. `adb pull` 回本地后按 md5 去重找过渡帧；
  5. **测完必须把 `animator_duration_scale` 改回 1**。
- UI 自动化用 `adb shell uiautomator dump` + `input tap/swipe/text`。`input text` 不支持中文，测试数据用英文名。
- OTA 更新可以本地闭环验证：在宿主机 `python -m http.server 8765` 提供一份 GitHub Release JSON（`tag_name` 写高版本、`assets[].browser_download_url` 指向同目录的 apk），App 里选「自定义地址」填 `http://10.0.2.2:8765/version.json`。明文 HTTP 只在 `app/src/debug/AndroidManifest.xml` 放开，所以要用 debug 包测；验完记得停掉服务、清掉临时清单。

## 发布

- 测试通过后**直接发布**，不必等确认：提交 → 打 `vMAJOR.MINOR.PATCH` 标签 → 推送标签，由 `.github/workflows/release.yml` 构建签名 APK 并创建 GitHub Release。
- `versionCode = MAJOR*100000 + MINOR*1000 + PATCH*10`，MINOR/PATCH 只能 0–99。
- **Release 只保留最近 3 个**：`.github/workflows/release-expiry.yml` 每天清理，`release.yml` 发布后也会立刻清一次。只删 Release 和附件，不动 git tag。
- 仓库为 **public**（OTA 需要匿名读取 Release）；签名材料在 `.release/release.jks` + `keystore.properties`，永远不提交。

## 代码约定

- 卡片与图片在应用私有目录下加密存储，不要引入网络权限或上传逻辑。
- UI 改动保持设计 token（`WalletDimens`、`WalletSpacing`、`WalletColors`），不要硬编码尺寸与颜色。
- 中文文案直接写在 Compose 里，不新增 string 资源即可，但不要混入英文占位。
