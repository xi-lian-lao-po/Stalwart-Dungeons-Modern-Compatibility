# 坚固地牢高版本兼容附属（非官方）

Unofficial Stalwart Dungeons Modern Compatibility for Minecraft 1.21.1 NeoForge. Install the [add-on](https://www.curseforge.com/minecraft/mc-mods/stalwart-dungeons-modern-compatibility-unofficial), [HPSlib 1.11.1+](https://www.curseforge.com/minecraft/mc-mods/hpslib), and the unchanged [Stalwart Dungeons 1.2.8](https://www.curseforge.com/minecraft/mc-mods/stalwart-dungeons/files/4703671) by Furti_Two and Zezer_123 in the `mods/` folder on both client and server. The add-on reads resources from the local original JAR.

[NeoForge 26.1.2 分支](https://github.com/xi-lian-lao-po/Stalwart-Dungeons-Modern-Compatibility/tree/2612neoforge)

目标环境为 Minecraft 1.21.1、NeoForge 21.1.267、Java 21。目标原包为 1.20.1 Forge 1.2.8。开发版已完成第一轮双端验证。

## 安装

客户端和专用服务器都需要将本附属、对应游戏版本的 [HPSlib 1.11.1 或更高版本](https://www.curseforge.com/minecraft/mc-mods/hpslib) 和原包放入各自的 `mods/` 根目录。原包只保留一份未改名、未修改的 [Stalwart Dungeons 1.2.8 正式包](https://www.curseforge.com/minecraft/mc-mods/stalwart-dungeons/files/4703671)，文件名为 `stalwart-dungeons-1.20.1-1.2.8.jar`。不要把原来的 1.20.1 Bug 修复附属一并装进 1.21.1。不要同时启用其他会执行旧版 Stalwart Dungeons 的加载工具或注册同名内容的模组。

HPSlib 校验文件名、入口类和 SHA-256，阻止旧 Forge 原包参与加载。兼容层使用独立 ID `stalwart_dungeons_modern_compat`，在内存中读取本地原包的指定资源。客户端还会静态读取 13 个模型的几何与 UV 数值，不加载原包类。不会解压、改写或运行原模组。启动诊断包含 `Stalwart Dungeons 1.2.8 verified`。

## 当前范围

三座地牢改用 1.21.1 原生结构生成。原包模板、纹理和模型在内存中挂载。当前源码包含 39 类方块、98 个物品注册名（含方块物品及内部图标）、21 个实体类型、3 个方块实体、2 个状态效果、2 种药水、2 个粒子类型、雷击附魔、传送器容器和两页创造物品栏。76 条原配方均已接入转换器。

- 在下界使用 `/locate structure stalwart_dungeons:awful_dungeon` 或 `/locate structure stalwart_dungeons:keeping_castle`。在末地使用 `/locate structure stalwart_dungeons:end_dungeon`。
- 使用下界之星激活祭坛。守卫城堡中的祭坛悬挂在天花板上。可以用爆炸破坏庇护者的外壳，外壳死亡后进入无甲阶段。下界守卫可用恐惧水晶驯服，驯服后空手右键切换跟随和坐下。
- 右键目标传送器绑定传送核心。空手打开出发端，把核心放入唯一的插槽，站上底座后潜行。当前按同一维度传送，生存模式每次承受 2 点魔法伤害。
- 骑乘潜影加农炮后，主手持 TNT、副手留空，右键开火。默认冷却 40 刻。炮弹按 TNT 强度 4 爆炸，默认会破坏地形。生存玩家徒手直接攻击炮台 6 次可回收。
- 雷击附魔默认要求潜行。调用原版闪电，保留雷击转化和原版起火逻辑，默认豁免施法者与掉落物的直接雷击。下界战锤在没有精准采集时按实际掉落物熔炼。
- 疣化钨装备升级在锻造台留空模板槽，放入相应钨装备与孢子瓶。下界合金战锤需要下界合金升级模板。
- 恐惧火枪和孢子瓶按住使用键，松开发射。旧地牢生成器只供有权限的创造玩家使用，会直接替换大范围方块。一般游玩请使用自然生成的地牢。

## 可调整项

- 在服务器配置中把 `cannonDamagesTerrain` 设为 `false` 可以保留炮弹伤害并关闭地形破坏。雷击保护、地牢高度、召唤数量和传送冷却也在服务器配置中。
- `stalwart_dungeons_modern_compat-startup.toml` 中的 `entityTrackingChunks` 默认 64，允许设置为 4 至 64，重启后生效。服务器实际会受玩家视距限制。
- 首领血量和攻击力在生成时按配置应用一次。旧实体保留已有属性和外部调整。

构建时用对应版本的 HPSlib 源码目录，或从其 JAR 中提取 `META-INF/hpslib/dependency-bootstrap/` 作为 SDK 目录。执行 `./gradlew.bat -PhpslibDir=SDK目录 -PhpslibJar=HPSlib文件路径 build`。测试时将构建出的完整附属、HPSlib 和原包一起放入独立实例的 `mods/`。

原作由 Furti_Two 和 Zezer_123 创作。本仓库仅提供非官方兼容附属，原包请从原作者页面获取。
