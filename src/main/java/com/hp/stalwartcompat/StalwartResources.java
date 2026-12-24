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
import org.hp.hpslib.archive.OriginalArchive;

final class StalwartResources {
    static final String NAME = "stalwart-dungeons-1.20.1-1.2.8.jar";
    private static final int SIZE = 1_049_721;
    private static final String SHA256 = "c0b967220e751629da248151a30d8d21f9cf3afc6c92da0aa8bd838a05f8fd7a";
    private static final Pattern CLIENT = Pattern.compile(
            "assets/stalwart_dungeons/(?:(?:blockstates|models|lang)/[a-z0-9_/]+[.]json|textures/[a-z0-9_/.-]+[.]png(?:[.]mcmeta)?)");
    private static final Pattern DATA = Pattern.compile(
            "data/(?:stalwart_dungeons/(?:(?:recipes|loot_tables|worldgen/(?:configured_feature|placed_feature))/[a-z0-9_/]+[.]json|structures/[a-z0-9_]+[.]nbt)|minecraft/tags/blocks/(?:mineable/pickaxe|walls)[.]json)");

    // 原包 4703671 的两端白名单快照，防止发现之后文件被调换或漏读。
    private static final String CLIENT_DIGEST = "938fe914688592279b686fd75903c38c2f3b06a16f321dadcb3f96541139362a";
    private static final String DATA_DIGEST = "573a7f27b87b0f08ac914911af9492899aadf36eb421621ad246a5759e7e1c51";

    private StalwartResources() {}

    static Map<String, byte[]> read(Path mods, boolean client, Map<String, LocalGeometry.Mesh> meshes) throws IOException {
        Map<String, byte[]> files = new HashMap<>();
        try (var archive = OriginalArchive.open(StalwartDungeonsModernCompat.MOD_ID, Catalog.NS)) {
            for (String key : archive.list("")) {
                if (!(DATA.matcher(key).matches() || client && CLIENT.matcher(key).matches())) continue;
                if (files.put(key, archive.read(key)) != null) throw new IOException("Repeated entry: " + key);
            }
        }
        if (!(client ? CLIENT_DIGEST : DATA_DIGEST).equals(digest(files))) {
            throw new IOException("Stalwart Dungeons resource snapshot mismatch");
        }
        if (client) readGeometry(mods.resolve(NAME), meshes);
        return Map.copyOf(files);
    }

    // 公共接口只读资源。模型元数据仍由客户端静态解析，不加载原包类。
    private static void readGeometry(Path source, Map<String, LocalGeometry.Mesh> meshes) throws IOException {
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
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                String key = e.getName();
                if (!key.startsWith(LocalGeometry.PREFIX) || !key.endsWith(".class")) continue;
                String id = key.substring(LocalGeometry.PREFIX.length(), key.length() - 6);
                if (LocalGeometry.NAMES.contains(id)) meshes.put(id, LocalGeometry.read(zip.readAllBytes()));
            }
        }
        if (!meshes.keySet().equals(LocalGeometry.NAMES)) throw new IOException("Incomplete client model metadata");
    }

    private static String digest(Map<String, byte[]> files) {
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            for (String path : new java.util.TreeSet<>(files.keySet())) {
                byte[] bytes = files.get(path);
                sha.update(path.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                sha.update((byte) 0);
                sha.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());
                sha.update(bytes);
            }
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
