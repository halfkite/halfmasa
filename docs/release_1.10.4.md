# HalfMasa 1.10.4

## 简体中文

本次更新覆盖 Minecraft 1.21 至 1.21.11、26.1 至 26.4.1。请按游戏版本选择一个 Fabric 安装包。

- **Masa 收藏**：修复 OMMC（Unofficial）等模组的 MagicLib 动作快捷键收藏后缺少“触发”按钮的问题。点击按钮会遵循原快捷键的按下、松开或双向触发设置。
- **掉落物倒计时**：修复使用 ItemPhysic 或 ItemPhysic Lite 替换掉落物渲染时，剩余时间标签可能消失的问题（#12）。
- **进度界面**：安装 Advancements Fullscreen 时，由它管理进度界面布局，避免与 HalfMasa 的布局调整冲突（#15）。
- **掉落物合并渲染**：新增三个默认开启、可独立关闭的选项，分别允许同种物品在耐久不同、附魔不同、或一件有附魔而另一件无附魔时合并显示。仅影响客户端渲染，原物品及其属性保持不变。

## English

This release covers Minecraft 1.21 through 1.21.11 and 26.1 through 26.4.1. Install only the Fabric JAR matching your game version.

- **Masa Favorites** — Restored the Trigger button for MagicLib action hotkeys from mods such as OMMC (Unofficial). The button respects the original press, release, or both setting.
- **Item despawn timer** — Fixed missing countdown labels when ItemPhysic or ItemPhysic Lite replaces dropped item rendering (#12).
- **Advancements** — HalfMasa now leaves the layout to Advancements Fullscreen when installed, preventing conflicting screen changes (#15).
- **Dropped item rendering** — Added three independent options, all enabled by default, to group items of the same type across durability differences, different enchantments, or a mix of enchanted and unenchanted items. Grouping affects client rendering only and preserves each item's data.
