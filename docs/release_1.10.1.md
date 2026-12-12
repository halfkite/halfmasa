# HalfMasa 1.10.1

## 简体中文

- **Minecraft 1.21.x · 流体透明度**。修复部分 Sodium 版本下调整水和岩浆透明度不生效的问题。HalfMasa 现在会单独检查 Sodium 的流体渲染接口。
- **Minecraft 26.4 · 配置界面**。修复搭配 MaLiLib 0.31.0 时，从 Mod Menu 打开 HalfMasa 配置界面导致的崩溃。此问题在未安装 Sodium 时也会出现。
- **Minecraft 26.4 · 界面渲染**。修复输入法预编辑文本、单人世界列表和多人服务器列表与新版渲染接口的兼容问题。
- **Minecraft 26.4 · 网络兼容性**。适配 Fabric 的网络通道查询接口，恢复物品消失计时、投影补货和 HalfMasa 辅助协议的注册检查。

## English

- **Minecraft 1.21.x · Fluid transparency** — Fixed water and lava transparency settings having no effect with some Sodium versions. HalfMasa now checks Sodium’s fluid rendering support separately.
- **Minecraft 26.4 · Configuration screen** — Fixed a crash when opening HalfMasa settings from Mod Menu with MaLiLib 0.31.0. This could also happen without Sodium.
- **Minecraft 26.4 · Interface rendering** — Updated IME composition text, the singleplayer world list and the multiplayer server list to use the new rendering API.
- **Minecraft 26.4 · Networking** — Restored Fabric channel registration checks for item despawn timers, Litematica restocking and the HalfMasa support protocol.
