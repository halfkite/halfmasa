# HalfMasa 1.11.1

## 简体中文

支持 Minecraft 1.21 至 1.21.11、26.1 至 26.4.1。请按游戏版本选择一个 Fabric 安装包。

- **投影容器预览** 在「扩展」中开启「容器预览优化」后，按投影的方块信息快捷键（默认按住 I）查看容器时也会生效。无需安装 MiniHUD，已修改的快捷键仍然有效。
- **减少重复计算** 同一帧的目标检查和绘制复用容器查询结果。投影世界与真实世界分别缓存，收到新数据后重新读取。
- **保留原有设置** 「MiniHUD 容器预览优化」更名为「容器预览优化」。默认关闭，升级会保留之前的开关和快捷键。
- **兼容性修复** 修复部分新版 MaLiLib 下查看容器或潜影盒时的崩溃，以及 Minecraft 26.3 使用新版 Fabric API 时 HalfMasa 网络协议注册失败的问题。

## English

Supports Minecraft 1.21 through 1.21.11 and 26.1 through 26.4.1. Install one Fabric JAR matching your game version.

- **Litematica previews** Enable Container Preview Optimization under Extensions to use it with Litematica’s block info key (hold I by default). MiniHUD is optional. Custom key bindings still work.
- **Less repeated work** Target checks and drawing reuse inventory lookups within a frame. The schematic and real world use separate entries that refresh when new data arrives.
- **Existing settings** MiniHUD Container Preview Optimization is now called Container Preview Optimization. It defaults to off and keeps your saved preference and hotkey.
- **Compatibility** Fixed container and shulker box preview crashes with newer MaLiLib releases and a network registration failure with newer Fabric API releases on Minecraft 26.3.
