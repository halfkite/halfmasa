# HalfMasa 1.8.2

## 简体中文

- **优化 Masa 配置界面的打开速度。** 收藏关闭时，按模组 ID 查找配置页，避免创建其他模组的配置界面。收藏开启时，没有收藏项的模组跳过配置索引和置顶排序。星标提示仅在收藏状态或语言变化时更新。
- **不可见方块可视化新增「禁用全部粒子时仍显示标记」。** 默认关闭，可绑定快捷键。开启后，即使 Tweakeroo 开启了「禁用全部粒子」，已选中的屏障、光源及结构空位标记仍可显示。其他粒子继续禁用，「仅按住显示」仍然生效。
- **修复 Minecraft 1.21–1.21.1 上的 JEI 界面冲突。** 这些版本暂时停用 HalfMasa 的 JEI 配方历史集成，保留 JEI 自带的物品列表、搜索框、书签、查询历史和配方页。REI 配方历史仍可使用。

## English

- **Improved startup performance for Masa configuration screens.** With Favorites disabled, the switcher looks up the current screen by mod ID without constructing other mods' screens. With Favorites enabled, mods without saved favorites skip configuration indexing and pin sorting. Star tooltips update only when the relevant state or language changes.
- **Added “Show Markers with Tweakeroo Particles Disabled.”** This optional, keybindable setting is off by default. When enabled, selected barrier, light, and structure void markers remain visible with Tweakeroo's Disable All Particles enabled. Other particles remain disabled, and Hold to Show still applies.
- **Fixed JEI interface conflicts on Minecraft 1.21–1.21.1.** HalfMasa's JEI recipe history integration is temporarily disabled for these versions. JEI's own item list, search box, bookmarks, lookup history, and recipe screen are available. REI recipe history is still supported.
