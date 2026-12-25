# HalfMasa 1.11.0

## 简体中文

支持 Minecraft 1.21 至 1.21.11、26.1 至 26.4.1。请按游戏版本选择一个 Fabric 安装包。

- **更好的条目选择器** 新增默认开启的黑白名单分组。点击加号创建分组，给每组设置独立开关和快捷键，也可以单独开关条目。解散含有条目的分组前会请求确认。
- **列表编辑** 保留原有窗口大小和布局，修复编辑下方条目时光标显示在首行的问题。
- **实体 NBT** 可以在实体 ID 后直接填写 SNBT，用于实体高亮、禁止渲染、合并渲染和范围喂食。选择器提供蓝色美西螈等预设。
- **实体禁止渲染** 用快捷键将准星指向的实体及其特征 NBT 加入名单。重复使用不会移除已有条目。
- **方块禁止渲染** 新增矿物白名单预设，保留矿物、水和岩浆，包括流动的水和岩浆。默认开启「保留光照效果」，让隐藏方块不再遮挡客户端光照。

## English

Supports Minecraft 1.21 through 1.21.11 and 26.1 through 26.4.1. Install one Fabric JAR matching your game version.

- **Better Entry Picker** now supports groups in allowlists and blocklists by default. Click + to create a group, assign a hotkey and toggle the group or individual entries. Disbanding a nonempty group requires confirmation.
- **List editing** keeps the original window size and layout. The caret now stays on the row being edited.
- **Entity NBT** filters accept SNBT directly after the entity ID for highlighting, hiding, grouped rendering and range feeding. Presets include the blue axolotl.
- **Entity hiding** now has a hotkey to add the targeted entity with identifying NBT. Pressing it again keeps the existing entry.
- **Block hiding** adds an ore allowlist preset that keeps water and lava visible, including flowing fluids. The new lighting option is enabled by default so hidden blocks no longer block client-side light.
