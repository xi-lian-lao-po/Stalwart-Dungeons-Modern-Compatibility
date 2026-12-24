package com.hp.stalwartcompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class Artillery extends PathfinderMob {
    private int hits;
    private float wheel;
    private float lastWheel;
    float wheelRotation(float partial) { return lastWheel + (wheel - lastWheel) * partial; }
    Artillery(EntityType<? extends Artillery> type, Level level) { super(type, level); setPersistenceRequired(); }
    @Override public void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput tag) { super.readAdditionalSaveData(tag); hits = tag.getIntOr("Dismantling", 0); }
    @Override public void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput tag) { super.addAdditionalSaveData(tag); tag.putInt("Dismantling", hits); }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith(Entity other) { return !isRemoved(); }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.isSpectator() || isVehicle() || player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
    @Override public void tick() {
        super.tick();
        if (getFirstPassenger() instanceof Player player) {
            setYRot(player.getYRot());
            setXRot(player.getXRot());
        }
        if (level().isClientSide()) {
            lastWheel = wheel;
            wheel += (float) ((getX() - xo) * getLookAngle().x + (getZ() - zo) * getLookAngle().z) * 4;
            return;
        }
    }
    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel damageLevel, DamageSource source, float damage) {
        if (isRemoved() || damage <= 0 || isInvulnerableTo(damageLevel, source)) return false;
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (!level().isClientSide()) discard();
            return true;
        }
        if (!(source.getDirectEntity() instanceof Player player) || player.isSpectator()) return false;
        if (!(level() instanceof ServerLevel server)) return true;
        if (player.isCreative()) discard();
        else if (++hits >= 6) {
            var drop = new ItemEntity(server, getX(), getY(), getZ(), new ItemStack(Content.CANNON.get()));
            drop.setPickUpDelay(10);
            if (server.addFreshEntity(drop)) discard();
        }
        return true;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem event) -> {
            if (fire(event.getEntity(), event.getHand())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (fire(event.getEntity(), event.getHand())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        });
    }

    private static boolean fire(Player player, InteractionHand hand) {
        if (!(player.getVehicle() instanceof Artillery cannon) || hand != InteractionHand.MAIN_HAND
                || player.isSpectator() || !player.getMainHandItem().is(Items.TNT) || !player.getOffhandItem().isEmpty()) return false;
        if (!(player.level() instanceof ServerLevel server) || player.getCooldowns().isOnCooldown(player.getMainHandItem())) return true;
        Vec3 eye = cannon.getEyePosition();
        Vec3 aim = player.getLookAngle();
        var round = new Shot(Inhabitants.ROUND.get(), server);
        round.setOwner(cannon);
        round.setPos(eye.add(0, -0.1, 0));
        round.shoot(aim.x, aim.y, aim.z, 2, 0);
        if (!server.addFreshEntity(round)) return true;
        player.getCooldowns().addCooldown(Items.TNT.getDefaultInstance(), 40);
        player.getMainHandItem().consume(1, player);
        server.playSound(null, cannon.blockPosition(), SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.NEUTRAL, 0.5F, 1);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, eye.x, eye.y, eye.z, 10, 0.5, 0.5, 0.5, 0);
        var hit = server.clip(new ClipContext(eye, eye.add(aim.scale(16)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, cannon));
        cannon.setDeltaMovement(Vec3.atCenterOf(hit.getBlockPos()).subtract(cannon.position()).scale(-0.06));
        cannon.hurtMarked = true;
        return true;
    }

    static final class Placement extends Item {
        Placement() { super(Content.props("shulker_cannon_item").stacksTo(1)); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            return place(level, player, player.blockPosition(), stack).consumesAction()
                    ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        @Override public InteractionResult useOn(UseOnContext context) {
            var level = context.getLevel();
            Player player = context.getPlayer();
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            return place(level, player, pos, context.getItemInHand());
        }
        private InteractionResult place(Level level, Player player, BlockPos pos, ItemStack stack) {
            if (player == null || player.isSpectator() || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
            if (level instanceof ServerLevel server) {
                var cannon = new Artillery(Inhabitants.CANNON.get(), server);
                cannon.setPos(Vec3.atBottomCenterOf(pos));
                cannon.setYRot(player.getYRot());
                if (!server.noCollision(cannon, cannon.getBoundingBox()) || !server.addFreshEntity(cannon)) return InteractionResult.FAIL;
                stack.consume(1, player);
                server.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.NEUTRAL, 1, 1);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
