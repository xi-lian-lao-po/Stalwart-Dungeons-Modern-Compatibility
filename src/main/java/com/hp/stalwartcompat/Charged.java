package com.hp.stalwartcompat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

abstract class Charged extends Item {
    Charged(Properties properties) { super(properties); }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.BOW; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }
    @Override public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (level instanceof ServerLevel server && user instanceof Player player && player.isAlive() && !player.isSpectator()
                && !stack.isEmpty() && !player.getCooldowns().isOnCooldown(stack)) {
            shoot(server, player, stack);
            return true;
        }
        return false;
    }
    abstract void shoot(ServerLevel level, Player player, ItemStack stack);
}
