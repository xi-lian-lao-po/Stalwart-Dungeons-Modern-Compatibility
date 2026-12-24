package com.hp.stalwartcompat;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.neoforged.neoforge.event.AddPackFindersEvent;

final class LocalPack extends AbstractPackResources {
    private final PackType type;
    private final Map<String, Map<String, byte[]>> files;

    private LocalPack(PackLocationInfo info, PackType type, Map<String, Map<String, byte[]>> files) {
        super(info);
        this.type = type;
        this.files = files;
    }

    static void install(AddPackFindersEvent event, Map<String, Map<String, byte[]>> files) {
        var type = event.getPackType();
        var label = Component.translatable("pack.stalwart_dungeons_modern_compat.local");
        var info = new PackLocationInfo(StalwartDungeonsModernCompat.MOD_ID + "_" + type.getDirectory(),
                label, PackSource.BUILT_IN, Optional.empty());
        var supplier = new Pack.ResourcesSupplier() {
            public PackResources openPrimary(PackLocationInfo location) {
                return new LocalPack(location, type, files);
            }
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return openPrimary(location);
            }
        };
        var meta = new Pack.Metadata(label, PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
        event.addRepositorySource(output -> output.accept(new Pack(info, supplier, meta,
                new PackSelectionConfig(true, Pack.Position.BOTTOM, true))));
    }

    @Override public IoSupplier<InputStream> getRootResource(String... elements) { return null; }

    @Override public IoSupplier<InputStream> getResource(PackType requested, ResourceLocation id) {
        if (requested != type) return null;
        byte[] data = files.getOrDefault(id.getNamespace(), Map.of()).get(id.getPath());
        return data == null ? null : () -> new ByteArrayInputStream(data);
    }

    @Override public void listResources(PackType requested, String namespace, String directory, ResourceOutput output) {
        if (requested != type) return;
        String prefix = directory.isEmpty() ? "" : directory + "/";
        files.getOrDefault(namespace, Map.of()).forEach((path, data) -> {
            if (path.startsWith(prefix)) output.accept(ResourceLocation.fromNamespaceAndPath(namespace, path),
                    () -> new ByteArrayInputStream(data));
        });
    }

    @Override public Set<String> getNamespaces(PackType requested) {
        return requested == type ? files.keySet() : Set.of();
    }

    @Override public void close() {}
}
