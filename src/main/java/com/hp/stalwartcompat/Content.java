package com.hp.stalwartcompat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Content {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Catalog.NS);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Catalog.NS);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Catalog.NS);
    private static final Map<String, Supplier<Block>> STONES = new LinkedHashMap<>();

    private static final Supplier<Item> NETHER_ICON = ITEMS.registerSimpleItem("logo_stalwart_dungeons");
    private static final Supplier<Item> END_ICON = ITEMS.registerSimpleItem("stalwart_dungeons_end_icon");
    static final Supplier<Item> SPORE_BOTTLE = ITEMS.register("spore_bottle", Ailments.BottleItem::new);
    static final Supplier<Item> CORE = ITEMS.register("teleporter_pearl", Teleporter.Core::new);
    static final Supplier<Item> CANNON = ITEMS.register("shulker_cannon_item", Artillery.Placement::new);
    static final Supplier<Item> ROUND = ITEMS.registerSimpleItem("cannon_pr", props -> props.durability(100));
    static final Supplier<Item> LEVITATION = ITEMS.registerSimpleItem("levitation_projectile", props -> props.durability(100));

    static Item.Properties props(String id) {
        return new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(Catalog.NS, id)));
    }

    public static Block block(String id) { return STONES.get(id).get(); }

    static void register(IEventBus bus) {
        for (String id : Catalog.BLOCKS) {
            var entry = BLOCKS.register(id, () -> stone(id));
            STONES.put(id, entry);
            if (id.endsWith("_spawn")) ITEMS.register(id, () -> new net.minecraft.world.item.GameMasterBlockItem(entry.get(), props(id).useBlockDescriptionPrefix()));
            else ITEMS.registerSimpleBlockItem(id, entry);
        }
        LegacyDungeons.register(bus);
        for (String id : Catalog.SPAWNERS) ITEMS.register(id, () -> new LegacyDungeons.Launcher(id));
        Catalog.MATERIALS.forEach(ITEMS::registerSimpleItem);
        ITEMS.register("ancient_fire", Relics.Fire::new);
        ITEMS.register("awful_gun", Relics.Gun::new);
        for (var id : Catalog.SPECIAL) {
            if (id.endsWith("_spawn_egg")) ITEMS.register(id, () -> Inhabitants.egg(id));
        }
        Equipment.register(bus, ITEMS);
        Artillery.register();
        tab("stalwart_dungeons", NETHER_ICON, false);
        tab("stalwart_dungeons_end", END_ICON, true);
        BLOCKS.register(bus);
        Teleporter.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }

    private static MapColor color(String id) {
        if (id.startsWith("soul_")) return MapColor.COLOR_BROWN;
        if (id.startsWith("purpur_bricks_and_endstone")) return MapColor.TERRACOTTA_WHITE;
        if (id.startsWith("purpur") || id.equals("chorundum_ore")) return MapColor.COLOR_MAGENTA;
        if (id.equals("tungsten_ore")) return MapColor.DEEPSLATE;
        return Catalog.end(id) ? MapColor.SAND : MapColor.NETHER;
    }

    private static Block stone(String id) {
        boolean soft = id.startsWith("nether_bricks_and_") || id.startsWith("purpur_bricks_and_endstone")
                || id.startsWith("transient_block_") || id.equals("spore_vaporizer") || id.equals("giddy_statue") || id.endsWith("_spawn");
        Properties properties = Properties.of().setId(net.minecraft.resources.ResourceKey.create(Registries.BLOCK,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(Catalog.NS, id))).mapColor(color(id));
        if (!soft) properties.requiresCorrectToolForDrops();
        boolean nether = id.startsWith("soul_") || id.startsWith("nether_bricks") || id.equals("pusher") || id.equals("igniter");
        boolean brick = id.startsWith("transient_block_") || id.equals("spore_vaporizer");
        properties.sound(brick ? SoundType.NETHER_BRICKS : nether ? SoundType.NETHERRACK : SoundType.STONE)
                .strength(2, nether || brick || id.startsWith("purpur_bricks_and_endstone") ? 30 : id.startsWith("purpur") ? 10 : 20);
        if (id.endsWith("_spawn")) return new LegacyDungeons.Trigger(properties.sound(SoundType.GRAVEL).strength(-1, 800000), id);
        if (id.equals("teleporter")) return new Teleporter(properties.strength(4, 10).lightLevel(s -> 5).noOcclusion());
        if (id.endsWith("_altar")) return new Activation.Altar(properties.strength(-1, id.equals("shelterer_altar") ? 80000 : 3600000));
        if (id.equals("spore_vaporizer")) return new Activation.Vaporizer(properties);
        if (id.equals("giddy_statue")) return new Activation.Statue(properties.strength(-1, 3600000).noOcclusion());
        if (Catalog.MECHANISMS.contains(id)) return Traps.create(id, properties);
        if (id.endsWith("_ore")) properties.strength(id.equals("chorundum_ore") ? 6 : 2, 10);
        if (id.endsWith("_slab")) return new SlabBlock(properties);
        if (id.endsWith("_wall")) return new WallBlock(properties.forceSolidOn());
        if (id.endsWith("_stairs")) {
            var parent = STONES.get(id.substring(0, id.length() - "_stairs".length()));
            return new StairBlock(parent.get().defaultBlockState(), properties);
        }
        return new Block(properties);
    }

    private static void tab(String id, Supplier<Item> icon, boolean end) {
        TABS.register(id, () -> CreativeModeTab.builder()
                .title(Component.translatable("item_group.stalwart_dungeons." + id))
                .icon(() -> new ItemStack(icon.get()))
                .displayItems((params, output) -> ITEMS.getEntries().forEach(item -> {
                    var path = item.getId().getPath();
                    if (path.endsWith("_spawn") || Catalog.SPAWNERS.contains(path)) return;
                    if (item == NETHER_ICON || item == END_ICON) return;
                    if (path.equals("transient_block_open") || path.equals("cannon_pr") || path.equals("levitation_projectile")) return;
                    if (Catalog.end(path) == end) output.accept(item.get());
                })).build());
    }
}
