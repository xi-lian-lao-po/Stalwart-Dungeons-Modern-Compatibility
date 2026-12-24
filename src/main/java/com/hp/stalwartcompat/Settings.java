package com.hp.stalwartcompat;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Settings {
    private static final ModConfigSpec.Builder START = new ModConfigSpec.Builder();
    static final ModConfigSpec.IntValue TRACKING = START.defineInRange("entityTrackingChunks", 64, 4, 64);
    static final ModConfigSpec STARTUP = START.build();
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue DUNGEONS = B.define("generateDungeons", true);
    public static final ModConfigSpec.IntValue MIN_Y = B.defineInRange("netherDungeonMinY", 34, 16, 90);
    public static final ModConfigSpec.IntValue MAX_Y = B.defineInRange("netherDungeonMaxY", 96, 40, 104);
    public static final ModConfigSpec.IntValue ISLAND = B.defineInRange("endDungeonMinSurfaceY", 45, 10, 120);
    static final ModConfigSpec.IntValue SPORES = B.defineInRange("maxNearbySporeProjectiles", 12, 2, 64);
    static final ModConfigSpec.IntValue ALLIES = B.defineInRange("maxNearbyGiddyBlazes", 6, 1, 32);
    static final ModConfigSpec.IntValue PORTAL = B.defineInRange("teleporterCooldownTicks", 40, 0, 200);
    static final ModConfigSpec.BooleanValue TNT = B.define("cannonDamagesTerrain", true);
    static final ModConfigSpec.BooleanValue SNEAK = B.define("thunderStrikeRequireSneak", true);
    static final ModConfigSpec.BooleanValue PROTECT = B.define("thunderStrikeProtectAttacker", true);
    record Stats(ModConfigSpec.DoubleValue health, ModConfigSpec.DoubleValue attack) {}
    private static Stats stats(String id, double health, double damage) {
        return new Stats(B.defineInRange(id + ".maxHealth", health, 1, 1024),
                B.defineInRange(id + ".attackDamage", damage, 0, 2048));
    }
    static final Stats KEEPER = stats("netherKeeper", 150, 30);
    static final Stats GHAST = stats("awfulGhast", 200, 25);
    static final Stats SHELL = stats("shelterer", 500, 3);
    static final Stats EXPOSED = stats("unarmoredShelterer", 80, 40);
    static final Stats BLAZE = stats("reinforcedBlaze", 20, 10);
    static final Stats PROPULK = stats("propulk", 8, 3);
    static final ModConfigSpec SPEC = B.build();

    private Settings() {}
}
