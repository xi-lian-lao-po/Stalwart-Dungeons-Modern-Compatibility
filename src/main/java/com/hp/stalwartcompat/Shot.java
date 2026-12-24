package com.hp.stalwartcompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

final class Shot extends ThrowableItemProjectile {
    Shot(EntityType<? extends Shot> type, Level level) { super(type, level); }
    private boolean round() { return getType() == Inhabitants.ROUND.get(); }
    private boolean levitating() { return getType() == Inhabitants.LEVITATION.get(); }
    @Override protected Item getDefaultItem() {
        return round() ? Content.ROUND.get() : levitating() ? Content.LEVITATION.get() : Items.FIRE_CHARGE;
    }
    @Override protected double getDefaultGravity() { return round() ? 0.04 : 0; }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > 200) discard();
    }

    static void launch(Mob mob, LivingEntity target, boolean levitation, float scale) {
        var shot = new Shot(levitation ? Inhabitants.LEVITATION.get() : Inhabitants.FLAME.get(), mob.level());
        shot.setOwner(mob);
        shot.setPos(mob.getEyePosition());
        shot.getPersistentData().putFloat("Power", (float)mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * scale);
        if (!levitation) {
            shot.getPersistentData().putBoolean("Gun", true);
            shot.igniteForSeconds(100);
        }
        Vec3 aim = target.getEyePosition().subtract(shot.position());
        shot.shoot(aim.x, aim.y, aim.z, levitation ? 1 : 2, 1);
        mob.level().addFreshEntity(shot);
    }

    @Override protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        var pos = hit.getLocation();
        boolean gun = getPersistentData().getBooleanOr("Gun", false);
        if (round()) {
            server.explode(this, pos.x, pos.y, pos.z, 4, Settings.TNT.get() ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        } else if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target) {
            var owner = getOwner() instanceof LivingEntity living ? living : null;
            if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
                discard();
                return;
            }
            if (owner == null || !owner.isAlliedTo(target)) {
                if (levitating()) target.hurt(damageSources().mobProjectile(this, owner), getPersistentData().getFloatOr("Power", 0));
                if (levitating()) target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200, 1));
                else {
                    target.igniteForSeconds(5);
                    target.addEffect(new MobEffectInstance(Ailments.BURNING, 200));
                    if ((gun || getOwner() != null && getOwner().getType() == Inhabitants.GHAST.get()) && target instanceof Player p) disable(p);
                }
            }
            if (gun && owner instanceof Player player) {
                var center = BlockPos.containing(pos);
                ignite(server, center, player);
                for (var side : Direction.Plane.HORIZONTAL) ignite(server, center.relative(side), player);
            }
        } else if (gun) {
            server.getEntitiesOfClass(Player.class, AABB.ofSize(pos, 4, 4, 4), Entity::isAlive).forEach(Shot::disable);
        }
        if (gun) server.explode(this, pos.x, pos.y, pos.z, 2, Level.ExplosionInteraction.NONE);
        discard();
    }

    private static void ignite(ServerLevel server, BlockPos pos, Player player) {
        if (server.mayInteract(player, pos) && server.isEmptyBlock(pos)
                && server.getBlockState(pos.below()).isFaceSturdy(server, pos.below(), Direction.UP))
            server.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
    }

    private static void disable(Player player) {
        for (var stack : java.util.List.of(player.getMainHandItem(), player.getOffhandItem())) if (!stack.isEmpty()) player.getCooldowns().addCooldown(stack, 150);
    }
}
