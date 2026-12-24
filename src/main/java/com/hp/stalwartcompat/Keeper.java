package com.hp.stalwartcompat;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

final class Keeper extends TamableAnimal {
    private final ServerBossEvent bar = new ServerBossEvent(java.util.UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    Keeper(EntityType<? extends Keeper> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 50;
    }

    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel damageLevel, net.minecraft.world.damagesource.DamageSource source, float amount) {
        return !Inhabitants.immune(this, source) && super.hurtServer(damageLevel, source, amount);
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() { return net.minecraft.sounds.SoundEvents.LAVA_AMBIENT; }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) { return net.minecraft.sounds.SoundEvents.NETHER_BRICKS_HIT; }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.minecraft.sounds.SoundEvents.NETHER_BRICKS_BREAK; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(3, new FollowOwnerGoal(this, 1, 10, 3));
        goalSelector.addGoal(4, new BreedGoal(this, 1));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, true, (candidate, world) -> !isTame()));
    }

    @Override public void onAddedToLevel() {
        super.onAddedToLevel();
        Inhabitants.configure(this, Settings.KEEPER);
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Inhabitants.item("awful_crystal")); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        Keeper child = Inhabitants.KEEPER.get().create(level, EntitySpawnReason.BREEDING);
        if (child == null) return null;
        child.snapTo(getX(), getY(), getZ(), getYRot(), 0);
        child.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.BREEDING, null);
        if (getOwnerReference() != null) {
            child.setOwnerReference(getOwnerReference());
            child.setTame(true, true);
        }
        return child;
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!isTame() && isFood(stack) && !player.isSpectator()) {
            if (!level().isClientSide()) {
                stack.consume(1, player);
                boolean success = random.nextInt(3) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player);
                if (success) {
                    tame(player);
                    setTarget(null);
                    getNavigation().stop();
                    setOrderedToSit(true);
                }
                level().broadcastEntityEvent(this, success ? (byte)7 : (byte)6);
            }
            return InteractionResult.SUCCESS;
        }
        if (isOwnedBy(player) && player.getItemInHand(hand).isEmpty()) {
            if (!level().isClientSide()) setOrderedToSit(!isOrderedToSit());
            return InteractionResult.SUCCESS;
        }
        return isTame() ? super.mobInteract(player, hand) : InteractionResult.PASS;
    }

    @Override protected void customServerAiStep(net.minecraft.server.level.ServerLevel aiLevel) {
        super.customServerAiStep(aiLevel);
        bar.setProgress(Math.clamp(getHealth()/getMaxHealth(), 0F, 1F));
        bar.setVisible(!isTame());
        if (!(level() instanceof ServerLevel level)) return;
        if (getHealth() > getMaxHealth() * (2F / 3F)) {
            for (var near : level.getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.ofSize(position(), 1, 1, 1), e ->
                    e != this && Ailments.susceptible(e) && !isAlliedTo(e) && !isOwnedBy(e) && e.isAlive() && !e.isSpectator()
                    && !(e instanceof Player p && p.isCreative()) && !e.hasEffect(Ailments.SPORE))) {
                near.addEffect(new MobEffectInstance(Ailments.SPORE, 600));
                level.sendParticles(Ailments.SPORE_DUST.get(), near.getX(), near.getY()+0.5, near.getZ(), 8, 0.4, 0.4, 0.4, 0);
            }
            return;
        }
        var target = getTarget();
        if (target == null || !target.isAlive() || isOwnedBy(target)) {
            if (isTame()) return;
            target = null;
        }
        int delay = getPersistentData().getIntOr("NextBlaze", 0);
        if (delay < 200) {
            getPersistentData().putInt("NextBlaze", delay + 1);
            return;
        }
        getPersistentData().putInt("NextBlaze", 0);
        if (target == null && level.getEntitiesOfClass(Player.class, net.minecraft.world.phys.AABB.ofSize(position(), 32, 24, 32),
                p -> p.isAlive() && !p.isSpectator()).isEmpty()) return;
        boolean announced = false;
        int remaining = Settings.ALLIES.get() - level.getEntities(this, net.minecraft.world.phys.AABB.ofSize(position(), 48, 32, 48),
                e -> e.isAlive() && e.getType() == Inhabitants.GIDDY.get()).size();
        for (var facing : Direction.Plane.HORIZONTAL) {
            if (remaining <= 0) break;
            var pos = blockPosition().relative(facing, 2);
            if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) continue;
            var blaze = Inhabitants.GIDDY.get().spawn(level, pos, EntitySpawnReason.MOB_SUMMONED);
            if (blaze == null || !blaze.isAddedToLevel()) continue;
            if (!announced) {
                level.playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.LAVA_EXTINGUISH,
                        net.minecraft.sounds.SoundSource.NEUTRAL, 1, 0.6F);
                announced = true;
            }
            blaze.setTarget(target);
            blaze.setDeltaMovement(0, 0.4, 0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX()+0.5, pos.getY()+1, pos.getZ()+0.5, 8, 0.4, 0.4, 0.4, 0);
            level.sendParticles(ParticleTypes.FLAME, pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5, 10, 0.3, 0.4, 0.3, 0.04);
            remaining--;
        }
    }
}
