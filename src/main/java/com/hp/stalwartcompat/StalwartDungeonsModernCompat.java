package com.hp.stalwartcompat;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.server.packs.PackType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import com.hp.stalwartcompat.world.SdWorldgenRegistry;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@Mod(StalwartDungeonsModernCompat.MOD_ID)
public final class StalwartDungeonsModernCompat {
    public static final String MOD_ID = "stalwart_dungeons_modern_compat";
    private static volatile Path verifiedArchive;

    public StalwartDungeonsModernCompat(IEventBus bus, ModContainer container) {
        if (ModList.get().isLoaded(Catalog.NS)) {
            throw new IllegalStateException("Stalwart Dungeons is already active. 请移除强制加载旧模组的工具或冲突版本。");
        }
        var mods = FMLPaths.MODSDIR.get();
        boolean client = FMLEnvironment.getDist().isClient();
        Map<String, byte[]> original;
        var meshes = new java.util.HashMap<String, LocalGeometry.Mesh>();
        try {
            original = OriginalArchive.read(mods, client, meshes);
        } catch (IOException e) {
            throw new IllegalStateException("Install one unmodified mods/" + OriginalArchive.NAME
                    + " (CurseForge file 4703671) on both sides. 请在双端 mods 根目录放置唯一一份指定原包。"
                    + " " + e.getMessage(), e);
        }
        container.registerConfig(ModConfig.Type.STARTUP, Settings.STARTUP);
        container.registerConfig(ModConfig.Type.SERVER, Settings.SPEC);
        SdWorldgenRegistry.register(bus);
        Inhabitants.register(bus);
        Ailments.register(bus);
        Content.register(bus);
        if (client) CreatureViews.register(bus, Map.copyOf(meshes));
        var assets = client ? Conversion.assets(original) : Map.<String, Map<String, byte[]>>of();
        var data = Conversion.data(original);
        bus.addListener((AddPackFindersEvent event) ->
                LocalPack.install(event, event.getPackType() == PackType.SERVER_DATA ? data : assets));
        verifiedArchive = mods.resolve(OriginalArchive.NAME).toAbsolutePath().normalize();
        LogUtils.getLogger().info("Stalwart Dungeons 1.2.8 verified for local resources only. Assets: {}, data: {}",
                assets.values().stream().mapToInt(Map::size).sum(), data.values().stream().mapToInt(Map::size).sum());
    }

    public static boolean isOriginal(Path path) {
        Path original = verifiedArchive;
        return original != null && path != null && original.equals(path.toAbsolutePath().normalize());
    }
}
