package com.hp.stalwartcompat;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class Sentinel extends Monster {
    Sentinel(EntityType<? extends Sentinel> type, Level level) {
        super(type, level);
        if (!blaze()) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Inhabitants.item("tungsten_axe")));
        xpReward = 5;
    }

    private boolean blaze() { return getType() == Inhabitants.GIDDY.get(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, false));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override protected void customServerAiStep(net.minecraft.server.level.ServerLevel aiLevel) {
        super.customServerAiStep(aiLevel);
        if (blaze() && !hasEffect(MobEffects.SLOW_FALLING)) addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60));
    }

    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel damageLevel, DamageSource source, float damage) {
        return !Inhabitants.immune(this, source) && super.hurtServer(damageLevel, source, damage);
    }
    @Override protected SoundEvent getAmbientSound() {
        return blaze() ? SoundEvents.LAVA_AMBIENT : SoundEvents.WITHER_SKELETON_AMBIENT;
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return blaze() ? SoundEvents.NETHER_BRICKS_HIT : SoundEvents.WITHER_SKELETON_HURT;
    }
    @Override protected SoundEvent getDeathSound() {
        return blaze() ? SoundEvents.NETHER_BRICKS_BREAK : SoundEvents.WITHER_SKELETON_DEATH;
    }
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(blaze() ? SoundEvents.NETHER_BRICKS_STEP : SoundEvents.WITHER_SKELETON_STEP, 0.15F, 1);
    }
}
