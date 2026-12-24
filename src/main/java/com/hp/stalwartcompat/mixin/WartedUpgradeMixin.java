package com.hp.stalwartcompat.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SmithingTransformRecipe.class)
abstract class WartedUpgradeMixin {
    @Shadow @Final private Ingredient template;
    @Shadow @Final private Ingredient base;
    @Shadow @Final private Ingredient addition;
    @Shadow @Final private ItemStack result;

    @Inject(method = "isIncomplete", at = @At("HEAD"), cancellable = true)
    private void stalwart$checkUpgrade(CallbackInfoReturnable<Boolean> callback) {
        if (!template.isEmpty()) return;
        var id = BuiltInRegistries.ITEM.getKey(result.getItem());
        if (id == null || !id.getNamespace().equals("stalwart_dungeons") || !id.getPath().startsWith("warted_tungsten_")) return;
        String original = id.getPath().substring("warted_".length());
        if (!java.util.Set.of("tungsten_shield", "tungsten_helmet", "tungsten_chestplate", "tungsten_leggings", "tungsten_boots").contains(original)) return;
        if (base.hasNoItems() || addition.hasNoItems()) return;
        if (base.test(new ItemStack(BuiltInRegistries.ITEM.get(id.withPath(original))))
                && addition.test(new ItemStack(BuiltInRegistries.ITEM.get(id.withPath("spore_bottle")))))
            callback.setReturnValue(false);
    }
}
