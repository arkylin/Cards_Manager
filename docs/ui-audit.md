# UI Audit — Baseline and Resolution

> Superseded 2026-11-18: the Liquid Glass direction below was replaced by the classic iOS grouped design. See `DESIGN.md`, `artifacts/finalhome2.png`, and `artifacts/crop5.png` for the current implementation.

基线设备：Pixel 9 Pro AVD，Android API 37.1，竖屏；截图 `artifacts/baseline-home.png`、`artifacts/baseline-form.png`。

## Findings

1. **材质不等于玻璃**：旧的 `GlassSurface` 只是半透明填充、1dp 边框、顶部白色渐变与 18dp 阴影；没有背景采样、光学色散、内缘阴影或交互光感，且被全局滥用为内容容器。
2. **层级失效**：表单页同时出现导航标题和页面大标题；整块表单又被玻璃包裹，控制层与内容层混为一体。首页空态与右上两个浮动按钮互相争夺注意力。
3. **排版漂移**：基础 type scale 之外存在 `30sp`、`15sp` 等局部硬编码；标题、说明与分组标题之间没有稳定节奏。
4. **间距不一致**：屏幕内边距 20dp，但表单内部 16/10/8、设置 18/14/12 等混合使用，缺少统一节奏。
5. **组件割裂**：Material `AlertDialog`、`OutlinedTextField`、`TextButton` 与自定义玻璃按钮混用；选项、危险操作与设置行没有统一状态语言。
6. **动效不完整**：只有 tween 展开与整页滑动；按钮无按压形变，卡片切换无空间连续性，也未适配减少动画。
7. **主题不完整**：玻璃仅用黑色/白色 alpha 模拟，浅色下形成灰色脏层；深色/浅色与三种风格的边缘光、阴影和折射色没有语义。
8. **可访问性缺口**：部分可点击容器视觉 40dp；自绘选择项缺少 selected 语义；错误/选中状态过度依赖颜色。

## Direction

采用“Liquid Layering”：内容层安静、实体化、无模糊；功能层仅由一枚液态玻璃材质系统承载，并通过面积与出现频率控制。导航与主操作悬浮；表单和设置恢复为正常分组表面。所有页面共享颜色、字体、间距、形状、运动与控件 token。

## Resolution

- 内容层统一使用 `GroupedSurface`、语义色与 4dp 间距基线；不再用玻璃包裹表单或设置分组。
- 功能层统一由 `GlassSurface` 承载。API 31+ 离屏捕捉真实背景并做 GPU 模糊，叠加深色/暖色色散、顶部镜面高光、内缘阴影和渐变亮边；滚动期间暂停采样以保证输入优先级，API 26–30 使用真实背景透射回退。
- 首页、表单、设置和锁屏统一大标题、浮动工具栏、主操作与紧凑标题的滚动切换。
- 统一 `WalletTextField`、`SegmentedControl`、`ChoiceChip`、`WalletSwitch`、`WalletDialog` 与危险操作样式，并补齐键盘焦点环、错误 live region、48dp 触控区及自适应大字体布局。
- 卡片翻面修复为正面读取方向正确；条码面板保持纯白静区与等宽数字；卡面文字区域增加局部压暗以保证照片背景可读性。
- 页面导航按前进/返回方向使用不同过渡；玻璃按压缩放、卡片展开、分段切换和翻转使用 spring 动画，并遵循系统减少动画设置。
- 浅色、深色及 `GLASS` / `MINIMAL` / `WARM` 组合均完成截图验证；正文、次要文字、按钮和导航栏对比度经过校准，Lint 通过。
