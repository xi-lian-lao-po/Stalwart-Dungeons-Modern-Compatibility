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
        Fire() { super(Content.props("ancient_fire").fireResistant().durability(250)); }
        @Override public ItemStackTemplate getCraftingRemainder(ItemInstance input) {
            var result = input instanceof ItemStack stack ? stack.copyWithCount(1) : ((ItemStackTemplate)input).withCount(1).create();
            if (result.isDamageableItem()) {
                if (result.getDamageValue() + 1 >= result.getMaxDamage()) return null;
                result.setDamageValue(result.getDamageValue()+1);
            }
            return ItemStackTemplate.fromNonEmptyStack(result);
        }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            var raw = player.getOffhandItem();
            if (hand != InteractionHand.MAIN_HAND || raw.isEmpty() || player.isSpectator() || player.getCooldowns().isOnCooldown(stack))
                return InteractionResult.PASS;
            // 客户端只同步了可熔炼物品集合，非原料必须允许继续尝试副手交互。
            if (!(level instanceof ServerLevel server)) {
                return level.recipeAccess().propertySet(RecipePropertySet.FURNACE_INPUT).test(raw)
                        ? InteractionResult.SUCCESS : InteractionResult.PASS;
            }
            var input = new SingleRecipeInput(raw.copyWithCount(1));
            var recipe = server.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level);
            if (recipe.isEmpty()) return InteractionResult.PASS;
            var cooked = recipe.get().value().assemble(input);
            if (cooked.isEmpty()) return InteractionResult.PASS;
            raw.consume(1, player);
            if (!player.isCreative()) stack.hurtAndBreak(2, player, hand.asEquipmentSlot());
            player.getInventory().placeItemBackInInventory(cooked);
            player.getCooldowns().addCooldown(stack, 10);
            server.playSound(null, player.blockPosition(), SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 0.5F);
            server.sendParticles(Ailments.ANCIENT_FLAME.get(), player.getX(), player.getY()+1, player.getZ(), 8, 0.2, 0.2, 0.2, 0);
            return InteractionResult.SUCCESS;
        }
    }

    static final class Gun extends Charged {
        Gun() { super(Content.props("awful_gun").durability(150)); }
        @Override void shoot(ServerLevel server, Player player, ItemStack stack) {
                var hand = player.getUsedItemHand();
                var shot = new Shot(Inhabitants.FLAME.get(), server);
                shot.setOwner(player);
                shot.setPos(player.getEyePosition());
                shot.getPersistentData().putBoolean("Gun", true);
                shot.igniteForSeconds(100);
                shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 2, 0);
                if (!server.addFreshEntity(shot)) return;
                player.getCooldowns().addCooldown(stack, 25);
                if (!player.isCreative()) stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
                server.playSound(null, player.blockPosition(), SoundEvents.GHAST_WARN, SoundSource.PLAYERS, 0.6F, 1);
        }
    }
}
