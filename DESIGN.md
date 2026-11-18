# Design System — Liquid Layering

## Direction

“Liquid Layering” 把卡包拆成两个稳定层级：安静的内容层，以及悬浮于其上的功能层。内容层使用略带暖意的纸张/石墨表面、克制阴影和清晰排版；只有导航、工具栏、主操作与短暂出现的菜单使用液态玻璃。玻璃不应成为卡片背景，也不应把表单内容包成一块巨大的透明面板。

参考 Apple HIG 的原则：Liquid Glass 用于区分控制与内容，而不是装饰内容；常规场景使用 regular 变体，通过折射、亮度调整、边缘高光与柔和阴影保证可读性。Android 上继续遵守系统返回、48dp 触控目标、文字缩放和减少动画设置。

## Design Tokens

### Color

| Token | Light | Dark | Purpose |
| --- | --- | --- | --- |
| `background` | `#F4F3EF` | `#08090B` | 内容层底色 |
| `backgroundRaised` | `#FBFAF7` | `#0F1114` | 大块内容底 |
| `surface` | `#FEFDFB` | `#141619` | 分组表面、列表 |
| `surfaceHigh` | `#FFFFFF` | `#1B1E22` | 输入框、次级表面 |
| `fieldFill` | `#ECEBE6` | `#1A1C20` | 无边框输入区域 |
| `divider` | `#171813` at 8% | `#FFFFFF` at 8% | 分隔线 |
| `textPrimary` | `#151714` | `#F6F5F1` | 主文字 |
| `textSecondary` | `#5F625C` | `#AFB2B7` | 说明文字 |
| `textTertiary` | `#6B6E67` | `#858A90` | 弱提示 |
| `accent` | `#535FDE` | `#9AA0FF` | 品牌交互色 |
| `onAccent` | `#FFFFFF` | `#11121A` | 强调色上的文字 |
| `accentSoft` | `#535FDE` at 12% | `#9AA0FF` at 14% | 选中态底色 |
| `danger` | `#C72E3B` | `#FF7179` | 破坏性操作 |
| `success` | `#2E7D4F` | `#5BD38A` | 安全/成功 |
| `glassTint` | white 38% | white 7% | 液态玻璃基础填充 |
| `glassTintStrong` | white 62% | white 11% | 关键工具的玻璃填充 |
| `glassEdge` | white 82% | white 24% | 外缘高光 |
| `glassShadow` | black 14% | black 45% | 柔和投影 |
| `glassRefractA/B` | brand cool/warm at 3–6% | brand cool/warm at 5–9% | 折射色散 |

主题风格只改变色温与饱和度，不改变层级规则：`GLASS` 为中性蓝紫，`MINIMAL` 为石墨单色，`WARM` 为暖砂/琥珀。任何主题下正文对比度不得下降。

### Typography

系统无衬线字体，遵循 Android 字体缩放。应用 token 映射到 Material 3：

- Display large: 36sp / 44sp / 700 / -0.6sp
- Headline large: 28sp / 34sp / 700 / -0.3sp
- Headline medium: 23sp / 29sp / 650
- Title large: 20sp / 26sp / 650
- Body large: 17sp / 24sp / 400
- Body medium: 15sp / 21sp / 400
- Body small: 13sp / 18sp / 400
- Label large: 16sp / 20sp / 600
- Label medium: 13sp / 17sp / 600 / 0.1sp
- Label small: 11sp / 14sp / 600 / 0.2sp

禁止在页面内散落 `fontSize = 15.sp` 等手工覆盖；需要新角色时先扩展 token。

### Spacing

4dp 基线：`4 / 8 / 12 / 16 / 20 / 24 / 32 / 40 / 48`。屏幕左右内边距 20dp，卡片间距 12dp，段落间距 32dp。标题与其说明间距 8dp，说明与内容间距 20dp。

### Shape

- 表单字段 / 小组件：14dp
- 内容分组：18dp
- 卡片：20dp
- 浮动工具栏 / 主操作：24dp
- 圆形图标按钮：50%
- 不使用 32dp 以上的胶囊化大卡片；胶囊只用于按钮和分段控件。

### Elevation

- 内容分组：0–1dp，依靠表面与分隔线。
- 液态玻璃：6–10dp 柔和阴影，只有一层。
- 主操作：8dp 有色阴影，不得叠加发光描边。

### Motion

- 即时按压反馈：90–140ms，scale 0.97。
- 常规状态切换：220–300ms，spring damping 0.82，stiffness 420。
- 卡片展开/折叠：spring(stiffness 360, damping 0.86)，不改变内容布局条件。
- 页面切换：220ms fade-through + 8dp 水平位移；返回更短。
- 减少动画开启时：取消页面位移与卡片旋转，缩短为 100–120ms 淡入淡出；玻璃按压不再缩放。

## Component Rules

- `GlassSurface`：仅用于浮动控制层。API 31+ 通过离屏 `GraphicsLayer` 捕捉真实背景并以 `RenderEffect` 模糊采样；API 26–30 回退为带色调的真实背景透射。其上叠加折射色层、顶部镜面高光、内缘阴影和外缘亮边。滚动进行中暂停离屏捕捉，避免与帧预算竞争；按压时保留可感知的形变。
- `PrimaryActionButton`：有色玻璃胶囊，仅一个主操作；不使用彩虹渐变或外发光。
- `WalletIconButton`：44dp 视觉圆，48dp 触控区，统一用圆角玻璃。
- `WalletToolbar`：返回/关闭在左，唯一主操作在右；页面滚动后淡入紧凑标题，不重复大标题。
- `GroupedSurface`：内容层标准表面，无模糊、无透光；圆角 18dp，1dp 分隔线。
- `WalletTextField`：无粗描边，默认浅色填充；聚焦时以 accent 细边与光标反馈。
- `SegmentedControl` / `ChoiceChip`：选中态使用 accent soft，不把每个选项做成独立玻璃卡。
- `WalletSwitch`：统一 51×31dp 视觉尺寸，48dp 触控范围，弹簧滑块。
- `WalletDialog`：玻璃浮层 + 暗幕；危险操作使用红色文字而不是红色大底。
- 卡片内容：卡面是唯一允许较丰富色彩与图像的内容表面；卡片工具位于卡外或明确的控制栏，不把操作玻璃覆盖在卡片信息上。

## Prohibitions

- 不用 Liquid Glass 包裹整张表单、设置分组或普通内容卡片。
- 不嵌套玻璃；玻璃内最多出现一层普通输入表面或图标。
- 不使用大面积透明背景、渐变文字、发光描边、彩色零偏移光晕。
- 不用同一套渐变主题替代内容层级。
- 不以 iOS 控件外形替代 Android 系统返回、触控目标与 TalkBack 语义。
