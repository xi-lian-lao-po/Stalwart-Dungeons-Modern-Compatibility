# 坚固地牢高版本兼容附属 · NeoForge 26.1.2

Unofficial Stalwart Dungeons Modern Compatibility for Minecraft 26.1.2 NeoForge. Install the [add-on](https://www.curseforge.com/minecraft/mc-mods/stalwart-dungeons-modern-compatibility-unofficial) and the unchanged [Stalwart Dungeons 1.2.8](https://www.curseforge.com/minecraft/mc-mods/stalwart-dungeons/files/4703671) by Furti_Two and Zezer_123 in the `mods/` folder on both client and server. The add-on reads resources from the local original JAR.

[NeoForge 1.21.1 分支](https://github.com/xi-lian-lao-po/Stalwart-Dungeons-Modern-Compatibility/tree/1211neoforge)

适用于 Minecraft 26.1.2、NeoForge 26.1.2.116 和 Java 25。当前工程版本为 `0.1.0-dev`，独立模组 ID 为 `stalwart_dungeons_modern_compat`，物品、方块、实体、地牢等内容沿用 `stalwart_dungeons` 命名空间。

## 安装

1. 玩家自行从 [Stalwart Dungeons 原项目](https://www.curseforge.com/minecraft/mc-mods/stalwart-dungeons) 获取 Forge 1.20.1 的 **1.2.8** 原包，保留文件名 `stalwart-dungeons-1.20.1-1.2.8.jar`。
2. 客户端和专服都将原包与此兼容附属放入各自实例的 `mods/` 根目录。开发运行时原包放在 `run/mods/`，兼容附属由 Gradle 加载。
3. 首次进入新世界后，可在下界定位 `stalwart_dungeons:awful_dungeon` 和 `stalwart_dungeons:keeping_castle`，在末地定位 `stalwart_dungeons:end_dungeon`。在旧世界中寻找地牢需要探索未生成区块。

NeoForge 会在日志中记录跳过旧 Forge 文件。兼容附属校验原包的文件名、长度、SHA-256 和重复副本，再从本地读取资源和模型几何数据。专服仅读取数据。原包代码不会由兼容附属加载执行，构建时不需要将原包加入编译依赖。请勿使用其他工具强制加载它。

## 配置与玩法

- `config/stalwart_dungeons_modern_compat-startup.toml` 控制实体追踪距离。
- `config/stalwart_dungeons_modern_compat-server.toml` 控制自然生成、高度、首领属性、传送冷却、雷击和潜影炮等。部分存档可使用各自的 `serverconfig/` 覆盖。默认潜影炮爆炸会破坏地形，整合包可将 `cannonDamagesTerrain` 改为 `false`。
- 钨护甲四件和钨盾使用锻造台升级。模板槽留空，放入对应钨装备和孢子瓶。下界合金锤需要下界合金升级模板、钻石锤和下界合金锭。
- 主手持远古之火，副手持可熔炼材料，使用一次消耗一个原料。传送器核心先绑定目标，再放入起点传送器，潜行触发同维度传送。

## 开发验证

使用 Java 25，在项目目录执行 `./gradlew.bat compileJava processResources`。

原作由 Furti_Two 和 Zezer_123 创作。本仓库仅提供非官方兼容附属，原包请从原作者页面获取。
