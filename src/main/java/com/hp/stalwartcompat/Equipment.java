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
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Catalog.NS);
    private static final Map<String, Holder<ArmorMaterial>> SUITS = new HashMap<>();
    private static Tier tools(String kind, boolean end) {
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
        return new SimpleTier(tag, end ? 2021 : 750, speed, bonus, end ? kind.equals("axe") ? 27 : 28 : 2,
                () -> repair(end ? "chorundum" : "tungsten_ingot"));
    }

    private static Tier hammerTier(String id) {
        var stone = BlockTags.INCORRECT_FOR_STONE_TOOL;
        var diamond = BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
        return switch (id) {
            case "wooden_hammer" -> new SimpleTier(stone,60,4,5,2,Tiers.WOOD::getRepairIngredient);
            case "stone_hammer" -> new SimpleTier(stone,131,4,6,2,() -> Ingredient.of(Items.COBBLESTONE));
            case "iron_hammer" -> new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL,250,6,7,2,Tiers.IRON::getRepairIngredient);
            case "golden_hammer" -> new SimpleTier(BlockTags.INCORRECT_FOR_GOLD_TOOL,32,12,5,2,Tiers.GOLD::getRepairIngredient);
            case "diamond_hammer" -> new SimpleTier(diamond,1561,8,8,2,Tiers.DIAMOND::getRepairIngredient);
            case "netherite_hammer" -> new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL,2032,9,9,2,Tiers.NETHERITE::getRepairIngredient);
            case "tungsten_hammer" -> new SimpleTier(diamond,750,8,10,2,() -> repair("tungsten_ingot"));
            case "nether_hammer" -> new SimpleTier(stone,2250,6,12,2,() -> Ingredient.of(Items.NETHER_BRICK));
            default -> throw new IllegalArgumentException(id);
        };
    }
    private static final ResourceKey<Enchantment> STRIKE = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(Catalog.NS, "thunder_strike"));
    private static final String OWNER = "StalwartThunderCaster";

    private static Ingredient repair(String material) {
        return Ingredient.of(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Catalog.NS, material)));
    }

    static void register(IEventBus bus, DeferredRegister.Items items) {
        for (String suit : List.of("chorundum", "tungsten", "warted_tungsten")) {
            boolean end = suit.equals("chorundum");
            SUITS.put(suit, MATERIALS.register(suit, () -> new ArmorMaterial(
                    Map.of(ArmorItem.Type.BOOTS, 4, ArmorItem.Type.LEGGINGS, end ? 8 : 7, ArmorItem.Type.CHESTPLATE, end ? 9 : 8, ArmorItem.Type.HELMET, 4),
                    end ? 18 : 9, SoundEvents.ARMOR_EQUIP_DIAMOND, () -> repair(end ? "chorundum" : "tungsten_ingot"),
                    List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(Catalog.NS, suit))),
                    end ? 2 : 1, 0.1F)));
        }
        MATERIALS.register(bus);
        for (var id : Catalog.GEAR) items.register(id, () -> create(id));
        NeoForge.EVENT_BUS.addListener(Equipment::suitEffects);
        NeoForge.EVENT_BUS.addListener(Equipment::smelt);
        NeoForge.EVENT_BUS.addListener(Equipment::protect);
        NeoForge.EVENT_BUS.addListener(Equipment::tooltip);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Equipment::shieldWear);
    }

    private static void shieldWear(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        if (!event.getBlocked() || event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)
                || player.hasInfiniteMaterials()) return;
        var stack = player.getUseItem();
        if (!(stack.getItem() instanceof ShieldItem) || !Catalog.NS.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) return;
        int wear = (int) Math.floor(event.getBlockedDamage() * 0.7);
        // 原版仅在伤害至少为三时扣除向下取整值加一，较小数值要单独处理。
        event.setShieldDamage(wear >= 4 ? wear - 1 : 0);
        if (wear > 0 && wear < 4) {
            stack.hurtAndBreak(wear, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
            if (stack.isEmpty()) player.stopUsingItem();
        }
    }

    private static Item create(String id) {
        boolean end = id.startsWith("chorundum");
        String family = end ? "chorundum" : id.startsWith("warted_") ? "warted_tungsten" : "tungsten";

        var p = new Item.Properties();
        String kind = id.substring(id.lastIndexOf('_')+1);
        Tier tier = kind.equals("dagger") ? new SimpleTier(BlockTags.INCORRECT_FOR_STONE_TOOL, 1650, 4, 2, 2,
                () -> repair("awful_crystal")) : tools(kind, end);
        return switch (kind) {
            case "helmet", "chestplate", "leggings", "boots" -> {
                var type = ArmorItem.Type.valueOf(kind.toUpperCase(Locale.ROOT));
                p.fireResistant().durability(type.getDurability(end ? 35 : 25));
                if (type != ArmorItem.Type.HELMET) yield new ArmorItem(SUITS.get(family), type, p);
                yield new ArmorItem(SUITS.get(family), type, p) {
                    private final ResourceLocation helmet = ResourceLocation.fromNamespaceAndPath(Catalog.NS,
                            "textures/entities/" + family + "_helmet_texture.png");
                    @Override public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot,
                            ArmorMaterial.Layer layer, boolean inner) {
                        return slot == EquipmentSlot.HEAD ? helmet : null;
                    }
                };
            }
            case "shield" -> new ShieldItem(p.durability(end ? 2021 : 750)) {
                @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
                    return tier.getRepairIngredient().test(repair);
                }
            };
            case "sword" -> new SwordItem(tier, p.attributes(SwordItem.createAttributes(tier, 3, end ? -2.4F : -2.2F)));
            case "pickaxe" -> new PickaxeItem(tier, p.attributes(DiggerItem.createAttributes(tier, 1, -2.8F)));
            case "axe" -> new AxeItem(tier, p.attributes(DiggerItem.createAttributes(tier, 1, end ? -2.8F : -3)));
            case "shovel" -> new ShovelItem(tier, p.attributes(DiggerItem.createAttributes(tier, 1, -3)));
            case "hoe" -> new HoeItem(tier, p.attributes(DiggerItem.createAttributes(tier, 0, -3)));
            case "dagger" -> new SwordItem(tier, p.fireResistant().attributes(SwordItem.createAttributes(tier, 3, -1.9F))) {
                @Override public boolean hurtEnemy(ItemStack item, LivingEntity victim, LivingEntity attacker) {
                    if (!victim.level().isClientSide) victim.removeAllEffects();
                    return super.hurtEnemy(item, victim, attacker);
                }
                @Override public boolean isValidRepairItem(ItemStack item, ItemStack material) {
                    return repair("awful_crystal").test(material);
                }
            };
            case "hammer" -> new Hammer(hammerTier(id), id);
            default -> throw new IllegalArgumentException(id);
        };
    }

    private static void suitEffects(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide || !(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem chest)) return;
        var material = chest.getMaterial();
        boolean end = material == SUITS.get("chorundum");
        boolean warted = material == SUITS.get("warted_tungsten");
        if (!end && !warted && material != SUITS.get("tungsten")) return;
        for (var stack : player.getArmorSlots()) {
            if (!(stack.getItem() instanceof ArmorItem part) || part.getMaterial() != material) return;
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

    private static final class Hammer extends PickaxeItem {
        final boolean hot;
        Hammer(Tier tier, String id) {
            super(tier, (id.equals("netherite_hammer") ? new Properties().fireResistant() : new Properties())
                    .attributes(DiggerItem.createAttributes(tier, 1, switch (id) {
                        case "iron_hammer" -> -3F;
                        case "diamond_hammer", "netherite_hammer", "tungsten_hammer" -> -2.8F;
                        default -> -3.1F;
                    })));
            this.hot = id.equals("nether_hammer");
        }
        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
            if (victim.level() instanceof ServerLevel level) {
                if (hot) victim.igniteForSeconds(12);
                if (!Settings.SNEAK.get() || attacker.isShiftKeyDown()) {
                    var holder = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(STRIKE);
                    int rank = holder.map(stack::getEnchantmentLevel).orElse(0);
                    if (rank > 0 && level.random.nextFloat() < (rank == 1 ? 0.1F : rank == 2 ? 0.4F : 0.6F)) {
                        var bolt = EntityType.LIGHTNING_BOLT.create(level);
                        if (bolt != null) {
                            bolt.moveTo(victim.position());
                            bolt.getPersistentData().putUUID(OWNER, attacker.getUUID());
                            if (attacker instanceof ServerPlayer player) bolt.setCause(player);
                            level.addFreshEntity(bolt);
                        }
                    }
                }
            }
            return super.hurtEnemy(stack, victim, attacker);
        }
    }

    private static void protect(EntityStruckByLightningEvent event) {
        var data = event.getLightning().getPersistentData();
        if (data.hasUUID(OWNER) && Settings.PROTECT.get() && (event.getEntity() instanceof ItemEntity
                || event.getEntity().getUUID().equals(data.getUUID(OWNER)))) event.setCanceled(true);
    }

    private static void smelt(BlockDropsEvent event) {
        var tool = event.getTool();
        if (!(tool.getItem() instanceof Hammer hammer) || !hammer.hot || event.getDrops().isEmpty()
                || event.getBreaker() instanceof Player player && player.isCreative()) return;
        var server = event.getLevel();
        var silk = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH);
        if (tool.getEnchantmentLevel(silk) > 0) return;
        var extra = new ArrayList<ItemEntity>();
        for (var drop : event.getDrops()) {
            var raw = drop.getItem();
            if (raw.isEmpty()) continue;
            var input = new SingleRecipeInput(raw.copyWithCount(1));
            var recipe = server.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, server);
            if (recipe.isEmpty()) continue;
            var result = recipe.get().value().assemble(input, server.registryAccess());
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
            default -> event.getItemStack().getItem() instanceof ArmorItem
                    ? id.getPath().substring(0, id.getPath().lastIndexOf('_')).replace("_armor", "") + "_armor" : null;
        };
        if (key != null) event.getToolTip().add(Component.translatable("tooltip.stalwart_dungeons." + key).withStyle(ChatFormatting.BLUE));
    }
}
