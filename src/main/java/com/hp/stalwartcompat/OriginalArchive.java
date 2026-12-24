package com.hp.stalwartcompat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipInputStream;

final class OriginalArchive {
    static final String NAME = "stalwart-dungeons-1.20.1-1.2.8.jar";
    private static final int SIZE = 1_049_721;
    private static final String SHA256 = "c0b967220e751629da248151a30d8d21f9cf3afc6c92da0aa8bd838a05f8fd7a";
    private static final Pattern CLIENT = Pattern.compile(
            "assets/stalwart_dungeons/(?:(?:blockstates|models|lang)/[a-z0-9_/]+[.]json|textures/[a-z0-9_/.-]+[.]png(?:[.]mcmeta)?)");
    private static final Pattern DATA = Pattern.compile(
            "data/(?:stalwart_dungeons/(?:(?:recipes|loot_tables|worldgen/(?:configured_feature|placed_feature))/[a-z0-9_/]+[.]json|structures/[a-z0-9_]+[.]nbt)|minecraft/tags/blocks/(?:mineable/pickaxe|walls)[.]json)");

    static Map<String, byte[]> read(Path mods, boolean client) throws IOException {
        return read(mods, client, new HashMap<>());
    }

    static Map<String, byte[]> read(Path mods, boolean client, Map<String, LocalGeometry.Mesh> meshes) throws IOException {
        Path source = mods.resolve(NAME);
        if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS) || Files.size(source) != SIZE) {
            throw new IOException("Missing or incorrect file: " + source);
        }
        byte[] bytes;
        try (var stream = Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS)) {
            bytes = stream.readNBytes(SIZE + 1);
        }
        try {
            if (!SHA256.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)))) {
                throw new IOException("Original archive checksum mismatch: " + source);
            }
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        try (var files = Files.newDirectoryStream(mods)) {
            for (Path file : files) {
                if (file.equals(source) || !file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")
                        || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
                if (Files.size(file) == SIZE && Files.mismatch(source, file) == -1L) {
                    throw new IOException("Duplicate Stalwart Dungeons archive: " + file + " 请移除重复原包");
                }
            }
        }
        // 只解析同一份已校验快照中的资源条目。旧版世界生成器和模组元数据均不挂载。
        Map<String, byte[]> files = new HashMap<>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                String key = e.getName();
                if (client && key.startsWith(LocalGeometry.PREFIX) && key.endsWith(".class")) {
                    String id = key.substring(LocalGeometry.PREFIX.length(), key.length() - 6);
                    if (LocalGeometry.NAMES.contains(id)) meshes.put(id, LocalGeometry.read(zip.readAllBytes()));
                    continue;
                }
                if (e.isDirectory() || !(DATA.matcher(key).matches() || client && CLIENT.matcher(key).matches())) continue;
                if (files.put(key, zip.readAllBytes()) != null) throw new IOException("Repeated entry: " + key);
            }
        }
        if (client && !meshes.keySet().equals(LocalGeometry.NAMES)) throw new IOException("Incomplete client model metadata");
        return Map.copyOf(files);
    }
}
