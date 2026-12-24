package com.hp.stalwartcompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class Guardian extends Monster {
    private final ServerBossEvent bar;
    private int cooldown = 30;
    private int dash;
    private Vec3 destination;
    private Vec3 chargeDirection;
    private boolean struck;

    Guardian(EntityType<? extends Guardian> type, Level level) {
        super(type, level);
        boolean boss = ghast() || shell() || exposed();
        if (boss) setPersistenceRequired();
        bar = boss ? new ServerBossEvent(java.util.UUID.randomUUID(), getDisplayName(), ghast() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE,
                BossEvent.BossBarOverlay.PROGRESS) : null;
        setNoGravity(!exposed());
        xpReward = boss ? 50 : 10;
    }

    private boolean ghast() { return getType() == Inhabitants.GHAST.get(); }
    private boolean shell() { return getType() == Inhabitants.SHELL.get(); }
    private boolean exposed() { return getType() == Inhabitants.EXPOSED.get(); }
    private boolean drone() { return getType() == Inhabitants.PROPULK.get(); }

    @Override protected void registerGoals() {
        if (shell()) return;
        if (exposed()) {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, false));
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.8));
        }
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void onAddedToLevel() {
        super.onAddedToLevel();
        Inhabitants.configure(this, ghast() ? Settings.GHAST : shell() ? Settings.SHELL :
                exposed() ? Settings.EXPOSED : drone() ? Settings.PROPULK : Settings.BLAZE);
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (bar != null) bar.addPlayer(player);
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bar != null) bar.removePlayer(player);
    }

    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel damageLevel, DamageSource source, float damage) {
        return !Inhabitants.immune(this, source) && super.hurtServer(damageLevel, source, damage);
    }

    @Override protected SoundEvent getAmbientSound() {
        return ghast() ? SoundEvents.GHAST_AMBIENT : drone() || shell() || exposed() ? null : SoundEvents.BLAZE_AMBIENT;
    }
    @Override protected SoundEvent getDeathSound() {
        return ghast() ? SoundEvents.GHAST_DEATH : drone() ? SoundEvents.SHULKER_BOX_CLOSE : shell() ?
                SoundEvents.BEACON_DEACTIVATE : exposed() ? SoundEvents.SHULKER_DEATH : SoundEvents.BLAZE_DEATH;
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return ghast() ? SoundEvents.GHAST_HURT : drone() || shell() ? SoundEvents.STONE_BREAK :
                exposed() ? SoundEvents.SHULKER_HURT : SoundEvents.BLAZE_HURT;
    }

    @Override public void die(DamageSource source) {
        if (dead || isRemoved()) return;
        super.die(source);
        if (!shell() || !dead || !(level() instanceof ServerLevel server)
                || getPersistentData().getBooleanOr("SheltererTransition", false)) return;
        getPersistentData().putBoolean("SheltererTransition", true);
        var next = Inhabitants.EXPOSED.get().spawn(server, blockPosition().above(), EntitySpawnReason.MOB_SUMMONED);
        if (next == null || !next.isAddedToLevel()) getPersistentData().remove("SheltererTransition");
        else {
            next.setTarget(getTarget());
            next.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override protected void customServerAiStep(net.minecraft.server.level.ServerLevel aiLevel) {
        super.customServerAiStep(aiLevel);
        if (bar != null) bar.setProgress(Math.clamp(getHealth()/getMaxHealth(), 0F, 1F));
        if (shell()) { setDeltaMovement(Vec3.ZERO); return; }
        if (exposed()) {
            if (onGround()) setDeltaMovement(getDeltaMovement().x, 0.25, getDeltaMovement().z);
            return;
        }
        if (!(level() instanceof ServerLevel server)) return;
        if (drone()) {
            if (hasEffect(MobEffects.LEVITATION)) removeEffect(MobEffects.LEVITATION);
            var contact = net.minecraft.world.phys.AABB.ofSize(position(), 2, 2, 2);
            for (var player : server.getEntitiesOfClass(Player.class, contact, p -> p.isAlive() && !p.isCreative()
                    && !p.isSpectator() && !p.hasEffect(MobEffects.LEVITATION)))
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.LEVITATION, 200, 2));
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || target.level() != level()) {
            dash = 0;
            wander(server);
            return;
        }
        getLookControl().setLookAt(target, 30, 30);
        Vec3 delta = target.getEyePosition().subtract(getEyePosition());
        if (ghast() && getHealth() <= getMaxHealth() * 0.5F) {
            charge(target, delta, server);
            return;
        }
        dash = 0;
        if (!ghast() && !drone()) {
            if (!isWithinMeleeAttackRange(target)) moveToward(delta, 0.22);
            else if (--cooldown <= 0 && hasLineOfSight(target)) {
                doHurtTarget(server, target);
                cooldown = 20;
            }
            return;
        }
        if (delta.lengthSqr() > 100 || !hasLineOfSight(target)) {
            moveToward(delta, drone() ? 0.3 : 0.4);
            return;
        }
        wander(server);
        if (--cooldown > 0) return;
        cooldown = 20;
        if (isWithinMeleeAttackRange(target)) doHurtTarget(server, target);
        else Shot.launch(this, target, drone(), drone() ? 1F / 3 : 0);
    }

    private void wander(ServerLevel server) {
        if (tickCount % 36 == 0 || destination == null || position().distanceToSqr(destination) < 1 || horizontalCollision) {
            destination = null;
            for (int i = 0; i < 5; i++) {
                var v = new Vec3(random.nextInt(13)-6, random.nextInt(7)-3, random.nextInt(13)-6);
                if (v.lengthSqr() > 1 && server.hasChunkAt(BlockPos.containing(position().add(v)))
                        && server.noCollision(this, getBoundingBox().move(v))) {
                    destination = position().add(v);
                    break;
                }
            }
        }
        if (destination != null) moveToward(destination.subtract(position()), 0.095);
    }

    private void moveToward(Vec3 delta, double speed) {
        setDeltaMovement(getDeltaMovement().scale(0.76).add(delta.normalize().scale(speed * 0.32)));
    }

    private void charge(LivingEntity target, Vec3 delta, ServerLevel level) {
        if (dash == 0) {
            if (--cooldown > 0) {
                if (cooldown < 12 && cooldown % 3 == 0) level.sendParticles(ParticleTypes.SMOKE, getX(), getEyeY(), getZ(), 8, 1, 0.4, 1, 0.03);
                return;
            }
            dash = 16;
            struck = false;
            chargeDirection = delta.normalize();
        }
        if (dash > 0) {
            if (delta.lengthSqr() < 32) chargeDirection = delta.normalize();
            setDeltaMovement(chargeDirection.scale(2.2));
        }
        if (!struck && getBoundingBox().inflate(0.5).intersects(target.getBoundingBox())) {
            struck = true;
            target.hurt(damageSources().mobAttack(this), (float)getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
        if (--dash == 0 || horizontalCollision) {
            dash = 0;
            cooldown = 32;
            setDeltaMovement(Vec3.ZERO);
        }
    }
}
