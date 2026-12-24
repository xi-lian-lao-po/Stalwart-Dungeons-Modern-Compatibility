package com.hp.stalwartcompat;

import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Inhabitants {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Catalog.NS);
    static final Supplier<EntityType<Ailments.Cocoon>> COCOON = type("nether_wart_cocoon", Ailments.Cocoon::new, MobCategory.MISC, 0.8F, 1.9F, true);
    static final Supplier<EntityType<Ailments.Cloud>> CLOUD = type("spore_projectile", Ailments.Cloud::new, MobCategory.MISC, 0.4F, 0.4F, true);
    static final Supplier<EntityType<Ailments.Bottle>> BOTTLE = type("projectile_spore_bottle", Ailments.Bottle::new, MobCategory.MISC, 0.5F, 0.5F, false);
    static final Supplier<EntityType<Sentinel>> GIDDY = type("giddy_blaze", Sentinel::new, MobCategory.MONSTER, 0.6F, 1.8F, true);
    static final Supplier<EntityType<Sentinel>> WITHER = type("incomplete_wither", Sentinel::new, MobCategory.MONSTER, 0.6F, 2.1F, true);
    static final Supplier<EntityType<Guardian>> REINFORCED = type("reinforced_blaze", Guardian::new, MobCategory.MONSTER, 0.6F, 1.8F, true);
    static final Supplier<EntityType<Guardian>> PROPULK = type("propulk", Guardian::new, MobCategory.MONSTER, 0.8F, 0.5F, false);
    static final Supplier<EntityType<Guardian>> GHAST = type("awful_ghast", Guardian::new, MobCategory.MONSTER, 4.5F, 4.5F, true);
    static final Supplier<EntityType<Keeper>> KEEPER = type("nether_keeper", Keeper::new, MobCategory.MONSTER, 1.0F, 2.3F, true);
    static final Supplier<EntityType<Guardian>> SHELL = type("shelterer", Guardian::new, MobCategory.MONSTER, 2.5F, 2.5F, true);
    static final Supplier<EntityType<Guardian>> EXPOSED = type("shelterer_without_armor", Guardian::new, MobCategory.MONSTER, 1.0F, 1.0F, false);
    static final Supplier<EntityType<Artillery>> CANNON = type("shulker_cannon", Artillery::new, MobCategory.MISC, 1.2F, 1.2F, true);
    static final Supplier<EntityType<Shot>> ROUND = type("projectile_cannon_pr", Shot::new, MobCategory.MISC, 0.5F, 0.5F, false);
    static final Supplier<EntityType<Shot>> LEVITATION = type("projectile_levitation_projectile", Shot::new, MobCategory.MISC, 0.5F, 0.5F, false);
    static final Supplier<EntityType<Shot>> FLAME = type("projectile_awful_gun", Shot::new, MobCategory.MISC, 0.5F, 0.5F, false);

    static final Map<String, Supplier<EntityType<LegacyDungeons.Missile>>> OTHER_SHOTS = new java.util.LinkedHashMap<>();
    static {
        for (String id : Catalog.ITEMS.stream().sorted().toList()) {
            if (id.endsWith("_shield") || Catalog.SPAWNERS.contains(id))
                OTHER_SHOTS.put(id, type("projectile_" + id, LegacyDungeons.Missile::new, MobCategory.MISC, 0.5F, 0.5F, false));
        }
    }

    private static <T extends Entity> Supplier<EntityType<T>> type(String name, EntityType.EntityFactory<T> make,
            MobCategory category, float width, float height, boolean fireproof) {
        return TYPES.register(name, () -> {
            var builder = EntityType.Builder.of(make, category).sized(width, height)
                    .clientTrackingRange(Settings.TRACKING.get()).setShouldReceiveVelocityUpdates(true)
                    .updateInterval(name.startsWith("projectile_") ? 1 : 3);
            if (fireproof) builder.fireImmune();
            return builder.build(net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE, net.minecraft.resources.Identifier.fromNamespaceAndPath(Catalog.NS, name)));
        });
    }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(GIDDY.get(), attributes(15, 8, 0.4, 2, 0.4, 0.3));
            event.put(WITHER.get(), attributes(30, 10, 0.3, 1.5, 0, 0));
            event.put(KEEPER.get(), attributes(150, 30, 0.4, 15, 1, 0.6));
            event.put(REINFORCED.get(), attributes(20, 10, 0.25, 15, 0.5, 0));
            event.put(PROPULK.get(), attributes(8, 3, 0.3, 10, 0, 0));
            event.put(GHAST.get(), attributes(200, 25, 0.4, 0, 1, 0));
            event.put(SHELL.get(), attributes(500, 3, 0.3, 0, 1, 0));
            event.put(EXPOSED.get(), attributes(80, 40, 0.3, 0, 1, 0));
            event.put(CANNON.get(), attributes(10, 3, 0.1, 0, 1, 0));
            event.put(COCOON.get(), attributes(20, 3, 0, 0, 1, 0));
        });
    }

    private static net.minecraft.world.entity.ai.attributes.AttributeSupplier attributes(double hp, double attack,
            double speed, double armor, double resistance, double knockback) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.FLYING_SPEED, speed).add(Attributes.ARMOR, armor)
                .add(Attributes.FOLLOW_RANGE, 16).add(Attributes.KNOCKBACK_RESISTANCE, resistance)
                .add(Attributes.ATTACK_KNOCKBACK, knockback).build();
    }

    static boolean immune(Entity entity, DamageSource source) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        var type = entity.getType();
        var direct = source.getDirectEntity();
        if (source.is(DamageTypes.FALL) && type != WITHER.get()) return true;
        if (type == EXPOSED.get()) return false;
        if (source.is(DamageTypes.DROWN) && type != GHAST.get()) return true;
        if (type == PROPULK.get()) return false;
        if (type == REINFORCED.get()) return direct instanceof AbstractArrow || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.TRIDENT);
        if (direct instanceof AbstractThrownPotion || direct instanceof AreaEffectCloud) return true;
        if (type == GIDDY.get() || type == KEEPER.get()) return source.is(DamageTypes.FALLING_ANVIL);
        if (source.is(DamageTypes.WITHER) || source.is(DamageTypes.WITHER_SKULL)) return true;
        return type == SHELL.get() && (direct instanceof Player || direct instanceof AbstractArrow
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.DRAGON_BREATH) || source.is(DamageTypes.FALLING_ANVIL)
                || source.is(DamageTypes.LIGHTNING_BOLT) || source.is(DamageTypes.TRIDENT));
    }

    static Item item(String name) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(Catalog.NS, name));
    }

    static Item egg(String name) {
        return switch (name) {
            case "reinforced_blaze_spawn_egg" -> new SpawnEggItem(Content.props(name).spawnEgg(REINFORCED.get()));
            case "incomplete_wither_spawn_egg" -> new SpawnEggItem(Content.props(name).spawnEgg(WITHER.get()));
            case "giddy_blaze_spawn_egg" -> new SpawnEggItem(Content.props(name).spawnEgg(GIDDY.get()));
            case "propulk_spawn_egg" -> new SpawnEggItem(Content.props(name).spawnEgg(PROPULK.get()));
            case "awful_ghast_spawn_egg" -> new SpawnEggItem(Content.props(name).spawnEgg(GHAST.get()));
            case "nether_keeper_spawn_egg" -> new SpawnEggItem(Content.props(name).spawnEgg(KEEPER.get()));
            case "shelterer_spawn_egg" -> new SpawnEggItem(Content.props(name).spawnEgg(SHELL.get()));
            default -> throw new IllegalArgumentException(name);
        };
    }

    static void configure(Mob mob, Settings.Stats stats) {
        if (!(mob.level() instanceof ServerLevel) || mob.getPersistentData().getBooleanOr("StalwartStatsApplied", false)) return;
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (health == null || attack == null) return;
        float fraction = mob.getHealth() / mob.getMaxHealth();
        health.setBaseValue(stats.health().get());
        attack.setBaseValue(stats.attack().get());
        mob.setHealth(mob.getMaxHealth() * fraction);
        mob.getPersistentData().putBoolean("StalwartStatsApplied", true);
    }
}
