package com.hp.stalwartcompat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.equipment.*;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Equipment {
    private static final Map<String, ArmorMaterial> SUITS = new HashMap<>();
    private static final Map<Item, String> WORN = new IdentityHashMap<>();
    private static TagKey<Item> repair(String material) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Catalog.NS, "repair/" + material));
    }
    private static ToolMaterial tools(String kind, boolean end) {
        float speed = end ? kind.equals("pickaxe") ? 10 : 11 : switch (kind) {
            case "axe", "hoe" -> 12;
            case "sword" -> 4;
            default -> 11;
        };
        float bonus = switch (kind) {
            case "axe" -> end ? 9 : 7.5F;
            case "hoe" -> 2;
            case "sword" -> end ? 5 : 4;
            case "pickaxe" -> end ? 4 : 3;
            default -> 4;
        };
        var tag = end ? BlockTags.INCORRECT_FOR_NETHERITE_TOOL : (kind.equals("sword") || kind.equals("hoe"))
                ? BlockTags.INCORRECT_FOR_STONE_TOOL : BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
        return new ToolMaterial(tag, end ? 2021 : 750, speed, bonus, end ? kind.equals("axe") ? 27 : 28 : 2,
                repair(end ? "chorundum" : "tungsten_ingot"));
    }

    private static ToolMaterial hammerTier(String id) {
        var stone = BlockTags.INCORRECT_FOR_STONE_TOOL;
        var diamond = BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
        return switch (id) {
            case "wooden_hammer" -> new ToolMaterial(stone,60,4,5,2,ToolMaterial.WOOD.repairItems());
            case "stone_hammer" -> new ToolMaterial(stone,131,4,6,2,repair("cobblestone"));
            case "iron_hammer" -> new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL,250,6,7,2,ToolMaterial.IRON.repairItems());
            case "golden_hammer" -> new ToolMaterial(BlockTags.INCORRECT_FOR_GOLD_TOOL,32,12,5,2,ToolMaterial.GOLD.repairItems());
            case "diamond_hammer" -> new ToolMaterial(diamond,1561,8,8,2,ToolMaterial.DIAMOND.repairItems());
            case "netherite_hammer" -> new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL,2032,9,9,2,ToolMaterial.NETHERITE.repairItems());
            case "tungsten_hammer" -> new ToolMaterial(diamond,750,8,10,2,repair("tungsten_ingot"));
            case "nether_hammer" -> new ToolMaterial(stone,2250,6,12,2,repair("nether_brick"));
            default -> throw new IllegalArgumentException(id);
        };
    }
    private static final ResourceKey<Enchantment> STRIKE = ResourceKey.create(Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath(Catalog.NS, "thunder_strike"));
    private static final String OWNER = "StalwartThunderCaster";

    static void register(IEventBus bus, DeferredRegister.Items items) {
        for (String suit : List.of("chorundum", "tungsten", "warted_tungsten")) {
            boolean end = suit.equals("chorundum");
            SUITS.put(suit, new ArmorMaterial(end ? 35 : 25,
                    Map.of(ArmorType.BOOTS, 4, ArmorType.LEGGINGS, end ? 8 : 7, ArmorType.CHESTPLATE, end ? 9 : 8, ArmorType.HELMET, 4),
                    end ? 18 : 9, SoundEvents.ARMOR_EQUIP_DIAMOND, end ? 2 : 1, 0.1F,
                    repair(end ? "chorundum" : "tungsten_ingot"),
                    ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(Catalog.NS, suit))));
        }
        for (var id : Catalog.GEAR) items.register(id, () -> create(id));
        NeoForge.EVENT_BUS.addListener(Equipment::suitEffects);
        NeoForge.EVENT_BUS.addListener(Equipment::smelt);
        NeoForge.EVENT_BUS.addListener(Equipment::protect);
        NeoForge.EVENT_BUS.addListener(Equipment::tooltip);
    }

    private static Item create(String id) {
        boolean end = id.startsWith("chorundum");
        String family = end ? "chorundum" : id.startsWith("warted_") ? "warted_tungsten" : "tungsten";

        var p = Content.props(id);
        String kind = id.substring(id.lastIndexOf('_')+1);
        ToolMaterial tier = kind.equals("dagger") ? new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 1650, 4, 2, 2,
                repair("awful_crystal")) : tools(kind, end);
        return switch (kind) {
            case "helmet", "chestplate", "leggings", "boots" -> {
                var type = ArmorType.valueOf(kind.toUpperCase(Locale.ROOT));
                var piece = new Item(p.fireResistant().humanoidArmor(SUITS.get(family), type));
                WORN.put(piece, family);
                yield piece;
            }
            case "shield" -> new ShieldItem(p.durability(end ? 2021 : 750).repairable(tier.repairItems())
                    .equippableUnswappable(EquipmentSlot.OFFHAND)
                    .delayedComponent(DataComponents.BLOCKS_ATTACKS, context -> new BlocksAttacks(
                            0.25F, 1, List.of(new BlocksAttacks.DamageReduction(90, Optional.empty(), 0, 1)),
                            new BlocksAttacks.ItemDamageFunction(0, 0, 0.7F),
                            Optional.of(context.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
                            Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK)))
                    .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK));
            case "sword" -> new Item(p.sword(tier, 3, end ? -2.4F : -2.2F));
            case "pickaxe" -> new Item(p.pickaxe(tier, 1, -2.8F));
            case "axe" -> new AxeItem(tier, 1, end ? -2.8F : -3, p);
            case "shovel" -> new ShovelItem(tier, 1, -3, p);
            case "hoe" -> new HoeItem(tier, 0, -3, p);
            case "dagger" -> new Item(p.fireResistant().sword(tier, 3, -1.9F)) {
                @Override public void hurtEnemy(ItemStack item, LivingEntity victim, LivingEntity attacker) {
                    if (!victim.level().isClientSide()) victim.removeAllEffects();
                    super.hurtEnemy(item, victim, attacker);
                }
            };
            case "hammer" -> new Hammer(hammerTier(id), id);
            default -> throw new IllegalArgumentException(id);
        };
    }

    private static void suitEffects(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide()) return;
        String material = WORN.get(player.getItemBySlot(EquipmentSlot.CHEST).getItem());
        if (material == null) return;
        boolean end = material.equals("chorundum");
        boolean warted = material.equals("warted_tungsten");
        for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            if (!material.equals(WORN.get(player.getItemBySlot(slot).getItem()))) return;
        }
        if (end) clear(player, MobEffects.LEVITATION);
        else {
            clear(player, MobEffects.WITHER);
            clear(player, warted ? Ailments.SPORE : Ailments.BURNING);
            if (!warted && player.isOnFire()) player.clearFire();
        }
    }

    private static void clear(Player player, Holder<MobEffect> effect) {
        if (player.hasEffect(effect)) player.removeEffect(effect);
    }

    private static final class Hammer extends Item {
        final boolean hot;
        Hammer(ToolMaterial tier, String id) {
            super((id.equals("netherite_hammer") ? Content.props(id).fireResistant() : Content.props(id))
                    .pickaxe(tier, 1, switch (id) {
                        case "iron_hammer" -> -3F;
                        case "diamond_hammer", "netherite_hammer", "tungsten_hammer" -> -2.8F;
                        default -> -3.1F;
                    }));
            this.hot = id.equals("nether_hammer");
        }
        @Override public void hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
            if (victim.level() instanceof ServerLevel level) {
                if (hot) victim.igniteForSeconds(12);
                if (!Settings.SNEAK.get() || attacker.isShiftKeyDown()) {
                    var holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(STRIKE);
                    int rank = holder.map(stack::getEnchantmentLevel).orElse(0);
                    if (rank > 0 && level.getRandom().nextFloat() < (rank == 1 ? 0.1F : rank == 2 ? 0.4F : 0.6F)) {
                        var bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
                        if (bolt != null) {
                            bolt.snapTo(victim.position());
                            bolt.getPersistentData().putString(OWNER, attacker.getStringUUID());
                            if (attacker instanceof ServerPlayer player) bolt.setCause(player);
                            level.addFreshEntity(bolt);
                        }
                    }
                }
            }
            super.hurtEnemy(stack, victim, attacker);
        }
    }

    private static void protect(EntityStruckByLightningEvent event) {
        var data = event.getLightning().getPersistentData();
        if (data.contains(OWNER) && Settings.PROTECT.get() && (event.getEntity() instanceof ItemEntity
                || event.getEntity().getStringUUID().equals(data.getStringOr(OWNER, "")))) event.setCanceled(true);
    }

    private static void smelt(BlockDropsEvent event) {
        var tool = event.getTool();
        if (!(tool.getItem() instanceof Hammer hammer) || !hammer.hot || event.getDrops().isEmpty()
                || event.getBreaker() instanceof Player player && player.isCreative()) return;
        var server = event.getLevel();
        var silk = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        if (tool.getEnchantmentLevel(silk) > 0) return;
        var extra = new ArrayList<ItemEntity>();
        for (var drop : event.getDrops()) {
            var raw = drop.getItem();
            if (raw.isEmpty()) continue;
            var input = new SingleRecipeInput(raw.copyWithCount(1));
            var recipe = server.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, server);
            if (recipe.isEmpty()) continue;
            var result = recipe.get().value().assemble(input);
            if (result.isEmpty()) continue;
            int total = raw.getCount() * result.getCount();
            int limit = result.getMaxStackSize();
            drop.setItem(result.copyWithCount(Math.min(total, limit)));
            for (int left = total-limit; left > 0; left -= limit) {
                var overflow = new ItemEntity(server, drop.getX(), drop.getY(), drop.getZ(), result.copyWithCount(Math.min(left, limit)));
                overflow.setDefaultPickUpDelay();
                extra.add(overflow);
            }
        }
        event.getDrops().addAll(extra);
    }

    private static void tooltip(ItemTooltipEvent event) {
        var id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (id == null || !Catalog.NS.equals(id.getNamespace())) return;
        String key = switch (id.getPath()) {
            case "awful_dagger", "awful_gun", "nether_hammer" -> id.getPath();
            case "shulker_cannon_item" -> "shulker_cannon";
            default -> WORN.containsKey(event.getItemStack().getItem())
                    ? id.getPath().substring(0, id.getPath().lastIndexOf('_')).replace("_armor", "") + "_armor" : null;
        };
        if (key != null) event.getToolTip().add(Component.translatable("tooltip.stalwart_dungeons." + key).withStyle(ChatFormatting.BLUE));
    }
}
