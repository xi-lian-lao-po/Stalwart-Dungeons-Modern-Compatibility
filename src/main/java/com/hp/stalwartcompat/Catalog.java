package com.hp.stalwartcompat;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class Catalog {
    static final String NS = "stalwart_dungeons";
    static final List<String> MASONRY = List.of(
            "soul_bricks", "soul_bricks_slab", "soul_bricks_stairs", "soul_bricks_wall",
            "soul_tiles", "soul_tiles_slab",
            "nether_bricks_and_netherrack", "nether_bricks_and_netherrack_slab", "nether_bricks_and_netherrack_stairs",
            "nether_bricks_and_soul_sand", "nether_bricks_and_soul_sand_slab", "nether_bricks_and_soul_sand_stairs",
            "tungsten_ore", "chorundum_ore", "chiseled_end_stone_bricks", "cracked_endstone_bricks",
            "purpur_bricks", "purpur_bricks_slab", "purpur_bricks_stairs", "purpur_bricks_wall",
            "purpur_bricks_and_endstone", "purpur_bricks_and_endstone_slab", "purpur_bricks_and_endstone_stairs");
    static final List<String> MECHANISMS = List.of("soul_magma_bricks", "transient_block_close", "transient_block_open",
            "teleporter", "pusher", "obsidian_striker", "shruster", "igniter", "giddy_statue", "spore_vaporizer",
            "nether_keeper_altar", "awful_ghast_altar", "shelterer_altar", "awful_dungeons_spawn", "keeping_castle_spawn", "ender_globe_spawn");
    static final List<String> SPAWNERS = List.of("awful_dungeon_spawner", "keeping_castle_spawner", "end_dungeon_spawner");
    static final List<String> BLOCKS = Stream.concat(MASONRY.stream(), MECHANISMS.stream()).toList();
    static final List<String> SPECIAL = List.of("logo_stalwart_dungeons", "stalwart_dungeons_end_icon",
            "teleporter_pearl", "spore_bottle", "shulker_cannon_item", "awful_gun", "ancient_fire",
            "cannon_pr", "levitation_projectile", "reinforced_blaze_spawn_egg", "incomplete_wither_spawn_egg",
            "giddy_blaze_spawn_egg", "propulk_spawn_egg", "awful_ghast_spawn_egg", "nether_keeper_spawn_egg", "shelterer_spawn_egg");
    static final List<String> MATERIALS = List.of("raw_tungsten", "tungsten_ingot", "chorundum",
            "blaze_armor_scrap", "void_crystal", "awful_crystal");
    static final List<String> GEAR = List.of(
            "tungsten_helmet", "tungsten_chestplate", "tungsten_leggings", "tungsten_boots",
            "warted_tungsten_helmet", "warted_tungsten_chestplate", "warted_tungsten_leggings", "warted_tungsten_boots",
            "chorundum_armor_helmet", "chorundum_armor_chestplate", "chorundum_armor_leggings", "chorundum_armor_boots",
            "tungsten_shield", "warted_tungsten_shield", "chorundum_shield", "awful_dagger",
            "tungsten_sword", "tungsten_pickaxe", "tungsten_axe", "tungsten_hoe", "tungsten_shovel",
            "chorundum_sword", "chorundum_pickaxe", "chorundum_axe", "chorundum_hoe", "chorundum_shovel",
            "wooden_hammer", "stone_hammer", "golden_hammer", "iron_hammer", "diamond_hammer",
            "netherite_hammer", "tungsten_hammer", "nether_hammer");
    static final Set<String> ITEMS = Stream.of(BLOCKS, SPAWNERS, MATERIALS, SPECIAL, GEAR).flatMap(List::stream).collect(Collectors.toUnmodifiableSet());

    static boolean end(String id) {
        return id.startsWith("teleporter") || id.startsWith("shelterer") || id.startsWith("propulk") || id.startsWith("shulker_")
                || id.equals("obsidian_striker") || id.equals("shruster") || id.equals("cannon_pr")
                || id.equals("levitation_projectile") || id.startsWith("purpur") || id.startsWith("chorundum") || id.equals("void_crystal")
                || id.equals("chiseled_end_stone_bricks") || id.equals("cracked_endstone_bricks");
    }
}
