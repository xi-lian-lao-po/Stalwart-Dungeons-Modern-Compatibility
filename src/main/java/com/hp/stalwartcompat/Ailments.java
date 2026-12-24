package com.hp.stalwartcompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Ailments {
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Catalog.NS);
    static final java.util.function.Supplier<SimpleParticleType> SPORE_DUST = PARTICLES.register("spore_particle", () -> new SimpleParticleType(false));
    static final java.util.function.Supplier<SimpleParticleType> ANCIENT_FLAME = PARTICLES.register("ancient_fire_particle", () -> new SimpleParticleType(false));
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Catalog.NS);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, Catalog.NS);
    static final DeferredHolder<MobEffect, MobEffect> SPORE = EFFECTS.register("spore",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x8D1B35) {
                @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return true; }
                @Override public boolean applyEffectTick(ServerLevel effectLevel, LivingEntity victim, int amplifier) {
                    if (victim.level() instanceof ServerLevel server && susceptible(victim) && !victim.isInWater()) {
                        if (victim.tickCount % 4 == 0) server.sendParticles(SPORE_DUST.get(), victim.getX(), victim.getY() + 0.5,
                                victim.getZ(), 3, 0.1, 0.1, 0.1, 0);
                        spread(server, victim.position(), 0.5, 300);
                    }
                    return true;
                }
            });
    static final DeferredHolder<MobEffect, MobEffect> BURNING = EFFECTS.register("burning",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x28C7CD) {
                @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return true; }
                @Override public boolean applyEffectTick(ServerLevel effectLevel, LivingEntity victim, int amplifier) {
                    if (victim.level() instanceof ServerLevel server && !victim.fireImmune() && victim.getRandom().nextFloat() < 0.01F) {
                        victim.hurt(server.damageSources().inFire(), 1);
                        server.sendParticles(ANCIENT_FLAME.get(), victim.getX(), victim.getY()+0.5,
                                victim.getZ(), 8, 0.2, 0.2, 0.2, 0);
                    }
                    return true;
                }
            });

    static void register(IEventBus bus) {
        EFFECTS.register(bus);
        PARTICLES.register(bus);
        POTIONS.register("spore", () -> new Potion("stalwart_dungeons.spore", new MobEffectInstance(SPORE, 3600)));
        POTIONS.register("burning", () -> new Potion("stalwart_dungeons.burning", new MobEffectInstance(BURNING, 3600)));
        POTIONS.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Ailments::expired);
    }

    static boolean susceptible(LivingEntity target) {
        return target.isAlive() && !(target instanceof Cocoon) && !target.isSpectator()
                && !(target instanceof Player player && player.isCreative()) && !warted(target);
    }

    private static boolean warted(LivingEntity target) {
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var item = target.getItemBySlot(slot);
            if (item.isEmpty() || !item.typeHolder().unwrapKey().orElseThrow().identifier().toString()
                    .startsWith("stalwart_dungeons:warted_tungsten_")) return false;
        }
        return true;
    }

    private static void expired(MobEffectEvent.Expired event) {
        var target = event.getEntity();
        var effect = event.getEffectInstance();
        if (event.isCanceled() || effect == null || !effect.getEffect().equals(SPORE) || !(target.level() instanceof ServerLevel server)
                || !susceptible(target) || target.getMaxHealth() > 100 || target.isPassenger() || target.isInWater()) return;
        if (!server.getEntitiesOfClass(Cocoon.class, target.getBoundingBox().inflate(0.1), Entity::isAlive).isEmpty()) return;
        Cocoon cocoon = new Cocoon(Inhabitants.COCOON.get(), server);
        cocoon.snapTo(target.getX(), target.getY(), target.getZ(), target.getYRot(), 0);
        if (!server.addFreshEntity(cocoon)) return;
        if (!target.startRiding(cocoon, true, true)) cocoon.discard();
        else server.playSound(null, target.blockPosition(), SoundEvents.WART_BLOCK_PLACE, SoundSource.NEUTRAL, 1, 1);
    }

    public static final class Cocoon extends PathfinderMob {
        Cocoon(EntityType<? extends Cocoon> type, Level level) {
            super(type, level);
            setPersistenceRequired();
        }
        @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel damageLevel, net.minecraft.world.damagesource.DamageSource source, float damage) {
            return !Inhabitants.immune(this, source) && super.hurtServer(damageLevel, source, damage);
        }
        @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
            if (dead || isRemoved()) return;
            var trapped = getFirstPassenger();
            super.die(source);
            if (!dead || !(level() instanceof ServerLevel server)) return;
            if (trapped instanceof LivingEntity victim && victim.isAlive()) {
                victim.stopRiding();
                victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 1));
            }
            server.levelEvent(2001, blockPosition(), net.minecraft.world.level.block.Block.getId(
                    net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK.defaultBlockState()));
        }
        @Override public boolean canRiderInteract() { return true; }
        @Override public boolean isPushable() { return false; }
        @Override protected void positionRider(Entity rider, MoveFunction move) {
            if (hasPassenger(rider)) move.accept(rider, getX(), getY(), getZ());
        }
        @Override public void tick() {
            super.tick();
            if (level().isClientSide() || !isAlive()) return;
            if (isInWater() || !isVehicle() && tickCount > 10) {
                ejectPassengers();
                discard();
                return;
            }
            if (!(getFirstPassenger() instanceof LivingEntity rider)) return;
            if (!susceptible(rider)) {
                ejectPassengers();
                discard();
                return;
            }
            rider.setShiftKeyDown(false);
            setYRot(rider.getYRot());
            setYBodyRot(getYRot());
            if ((tickCount & 3) == 1) {
                rider.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 6, 0, false, false));
                rider.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6, 1, false, false));
                // 凋零二级按剩余时间的二十刻倍数结算，短时间反复覆盖会导致永远不触发。
                if (!rider.hasEffect(MobEffects.WITHER)) rider.addEffect(new MobEffectInstance(MobEffects.WITHER, 20, 1, false, false));
                addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 6, 0, false, false));
            }
        }
    }

    static void spread(ServerLevel level, Vec3 center, double radius, int ticks) {
        for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, radius*2, radius*2, radius*2))) {
            if (susceptible(living) && !living.hasEffect(SPORE)) living.addEffect(new MobEffectInstance(SPORE, ticks));
        }
    }

    static final class Cloud extends Entity {
        Cloud(EntityType<? extends Cloud> type, Level level) { super(type, level); }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput tag) { tickCount = tag.getIntOr("Age", 0); }
        @Override protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput tag) { tag.putInt("Age", tickCount); }
        @Override public boolean hurtServer(ServerLevel server, net.minecraft.world.damagesource.DamageSource source, float amount) {
            if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
            discard();
            return true;
        }
        @Override public boolean isPickable() { return isAlive(); }
        @Override public void tick() {
            super.tick();
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().multiply(0.96, 0.95, 0.96).add(0, -0.002, 0));
            if (level() instanceof ServerLevel server) {
                if (onGround() || tickCount >= 160) { discard(); return; }
                spread(server, position(), 0.5, 300);
            } else {
                for (int i = 0; i < 3; i++) level().addParticle(SPORE_DUST.get(),
                        getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, 0, 0);
            }
        }
        @Override public InteractionResult interact(Player player, InteractionHand hand, Vec3 hit) {
            ItemStack stack = player.getItemInHand(hand);
            if (isRemoved() || player.isSpectator() || !stack.is(Items.GLASS_BOTTLE)) return InteractionResult.PASS;
            if (level() instanceof ServerLevel server) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Content.SPORE_BOTTLE.get())));
                server.playSound(null, blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.5F, 1);
                discard();
            }
            return InteractionResult.SUCCESS;
        }
    }

    static final class Bottle extends ThrowableItemProjectile {
        Bottle(EntityType<? extends Bottle> type, Level level) { super(type, level); }
        @Override protected Item getDefaultItem() { return Content.SPORE_BOTTLE.get(); }
        @Override protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (!(level() instanceof ServerLevel level) || isRemoved()) return;
            var p = hit.getLocation();
            level.sendParticles(SPORE_DUST.get(), p.x, p.y, p.z, 6, 0.2, 0.1, 0.2, 0);
            level.playSound(null, BlockPos.containing(p), SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 0.5F, 1);
            if (hit instanceof net.minecraft.world.phys.EntityHitResult direct) {
                if (direct.getEntity() instanceof LivingEntity living && susceptible(living))
                    living.addEffect(new MobEffectInstance(SPORE, 600));
            } else spread(level, p, 1.5, 600);
            discard();
        }
    }

    static final class BottleItem extends Charged {
        BottleItem() { super(Content.props("spore_bottle").stacksTo(16)); }
        @Override void shoot(ServerLevel level, Player player, ItemStack stack) {
            var projectile = new Bottle(Inhabitants.BOTTLE.get(), level);
            projectile.setOwner(player);
            projectile.setPos(player.getX(), player.getEyeY()-0.1, player.getZ());
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), -20, 0.75F, 1);
            if (level.addFreshEntity(projectile)) {
                stack.consume(1, player);
                player.getCooldowns().addCooldown(stack, 10);
            }
        }
    }
}
