# HalfMasa 1.8.3

## 简体中文

- **修复 Jade 启动兼容性。** HalfMasa 会在加载前检查大木桶预览所需的 Jade 接口。接口齐全时启用扩展，缺少接口时由 Jade 显示自身的提示。Minecraft 1.21 和 Jade 15.1.5 的组合已通过启动验证。
- **适配 Litematica Printer Hana 的条目选择器。** 破坏和挖掘的黑白名单、填充方块、排流体替换方块，以及破基岩白名单均可用四格按钮搜索并选择方块。铺盖名单仍可在文本框中填写 `#minecraft:slabs` 等标签。
- 两项修复覆盖项目的十个 Fabric 构建目标。请下载与你的 Minecraft 版本对应的 JAR。

## English

- **Fixed a startup crash with older Jade versions.** HalfMasa checks for the API used by its large barrel preview before loading the integration. Jade's own tooltips remain available when the API is missing. Startup was verified on Minecraft 1.21 with Jade 15.1.5.
- **Added Better Registry Picker support for Litematica Printer Hana.** Use the four-tile button in the breaking and excavation allowlists and blocklists, fill block list, fluid replacement block list, and bedrock allowlist. Cover filters still accept tags such as `#minecraft:slabs` in the text editor.
- Both fixes are available for all ten Fabric build targets. Download the JAR for your Minecraft version.
