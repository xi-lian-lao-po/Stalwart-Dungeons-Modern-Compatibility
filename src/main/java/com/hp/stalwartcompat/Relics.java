package com.hp.stalwartcompat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

final class Relics {
    static final class Fire extends Item {
        Fire() { super(new Properties().fireResistant().durability(250)); }
        @Override public boolean hasCraftingRemainingItem(ItemStack stack) { return true; }
        @Override public ItemStack getCraftingRemainingItem(ItemStack stack) {
            var result = stack.copyWithCount(1);
            if (!result.isDamageableItem()) return result;
            if (result.getDamageValue() + 1 >= result.getMaxDamage()) return ItemStack.EMPTY;
            result.setDamageValue(result.getDamageValue()+1);
            return result;
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            var raw = player.getOffhandItem();
            if (hand != InteractionHand.MAIN_HAND || raw.isEmpty() || player.isSpectator() || player.getCooldowns().isOnCooldown(this))
                return InteractionResultHolder.pass(stack);
            var input = new SingleRecipeInput(raw.copyWithCount(1));
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
            if (recipe.isEmpty()) return InteractionResultHolder.pass(stack);
            if (level instanceof ServerLevel server) {
                var cooked = recipe.get().value().assemble(input, server.registryAccess());
                if (cooked.isEmpty()) return InteractionResultHolder.pass(stack);
                raw.consume(1, player);
                if (!player.isCreative()) stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
                player.getInventory().placeItemBackInInventory(cooked);
                player.getCooldowns().addCooldown(this, 10);
                server.playSound(null, player.blockPosition(), SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 0.5F);
                server.sendParticles(Ailments.ANCIENT_FLAME.get(), player.getX(), player.getY()+1, player.getZ(), 8, 0.2, 0.2, 0.2, 0);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    static final class Gun extends Charged {
        Gun() { super(new Properties().durability(150)); }
        @Override void shoot(ServerLevel server, Player player, ItemStack stack) {
                var hand = player.getUsedItemHand();
                var shot = new Shot(Inhabitants.FLAME.get(), server);
                shot.setOwner(player);
                shot.setPos(player.getEyePosition());
                shot.getPersistentData().putBoolean("Gun", true);
                shot.igniteForSeconds(100);
                shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 2, 0);
                if (!server.addFreshEntity(shot)) return;
                player.getCooldowns().addCooldown(this, 25);
                if (!player.isCreative()) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                server.playSound(null, player.blockPosition(), SoundEvents.GHAST_WARN, SoundSource.PLAYERS, 0.6F, 1);
        }
    }
}
