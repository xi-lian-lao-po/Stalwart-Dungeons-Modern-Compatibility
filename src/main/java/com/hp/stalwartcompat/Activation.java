package com.hp.stalwartcompat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

final class Activation {
    static final class Altar extends Block {
        Altar(Properties p) { super(p); }
        @Override protected MapCodec<Altar> codec() { return simpleCodec(Altar::new); }
        @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            if (!stack.is(Items.NETHER_STAR)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
            if (player.isSpectator() || player.getCooldowns().isOnCooldown(Items.NETHER_STAR)) return ItemInteractionResult.FAIL;
            boolean keeper = state.is(Content.block("nether_keeper_altar"));
            boolean shell = state.is(Content.block("shelterer_altar"));
            EntityType<? extends Mob> type = keeper ? Inhabitants.KEEPER.get() : shell ? Inhabitants.SHELL.get() : Inhabitants.GHAST.get();
            BlockPos spawn = keeper ? pos.below(3) : shell ? pos.above(2) : pos.above();
            if (keeper && !clear(server, spawn, type)) spawn = pos.above();
            if (!clear(server, spawn, type)) return ItemInteractionResult.FAIL;
            var mob = type.spawn(server, spawn, MobSpawnType.MOB_SUMMONED);
            if (mob == null || !mob.isAddedToLevel()) return ItemInteractionResult.FAIL;
            if (!player.isCreative()) mob.setTarget(player);
            stack.consume(1, player);
            player.getCooldowns().addCooldown(Items.NETHER_STAR, 20);
            server.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1, 1);
            return ItemInteractionResult.CONSUME;
        }
        private static boolean clear(ServerLevel level, BlockPos pos, EntityType<?> type) {
            var area = type.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(pos));
            return level.noCollision(area) && level.getEntitiesOfClass(Mob.class, area, Entity::isAlive).isEmpty();
        }
    }

    abstract static class Sensor extends Traps.Facing {
        Sensor(Properties p) { super(p); }
        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState prior, boolean moving) {
            if (!level.isClientSide && !prior.is(this)) level.scheduleTick(pos, this, 10);
        }
        boolean near(ServerLevel level, BlockPos pos, double radius) {
            var origin = this instanceof Statue ? Vec3.atBottomCenterOf(pos) : Vec3.atCenterOf(pos);
            var bounds = AABB.ofSize(origin, radius*2, radius*2, radius*2);
            return !level.getEntitiesOfClass(Player.class, bounds, p -> p.isAlive() && !p.isSpectator()).isEmpty();
        }
    }

    static final class Statue extends Sensor {
        private static final net.minecraft.world.phys.shapes.VoxelShape BODY = box(3, 0, 3, 13, 26, 13);
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) { return BODY; }
        Statue(Properties p) { super(p); }
        @Override protected MapCodec<Statue> codec() { return simpleCodec(Statue::new); }
        @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            var type = Inhabitants.GIDDY.get();
            // 雕像占据生成位置，检查头顶净空和周围实体时排除雕像自身。
            if (near(level, pos, 2.5) && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                    && level.getEntitiesOfClass(LivingEntity.class, type.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(pos)),
                    entity -> entity.isAlive() && !entity.isSpectator()).isEmpty()) {
                var blaze = type.spawn(level, pos, MobSpawnType.MOB_SUMMONED);
                if (blaze != null && blaze.isAddedToLevel()) {
                    if (level.getBlockState(pos).is(this)) level.removeBlock(pos, false);
                    level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.NEUTRAL, 1, 0.6F);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX()+0.5, pos.getY()+1, pos.getZ()+0.5, 8, 0.4, 0.4, 0.4, 0);
                    level.sendParticles(ParticleTypes.FLAME, pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5, 15, 0.3, 0.5, 0.3, 0.04);
                    return;
                }
            }
            level.scheduleTick(pos, this, 10);
        }
    }

    static final class Vaporizer extends Sensor {
        Vaporizer(Properties p) { super(p); }
        @Override protected MapCodec<Vaporizer> codec() { return simpleCodec(Vaporizer::new); }
        @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            level.scheduleTick(pos, this, 10);
            if (!near(level, pos, 8) || level.getEntitiesOfClass(Ailments.Cloud.class, AABB.ofSize(Vec3.atCenterOf(pos), 16, 16, 16)).size() >= Settings.SPORES.get()) return;
            var facing = state.getValue(FACING);
            var forward = Vec3.atLowerCornerOf(facing.getNormal());
            var cloud = new Ailments.Cloud(Inhabitants.CLOUD.get(), level);
            cloud.setPos(Vec3.atCenterOf(pos).add(forward.scale(0.8)));
            if (!level.noCollision(cloud, cloud.getBoundingBox())) return;
            cloud.setDeltaMovement(forward.scale(0.35));
            level.addFreshEntity(cloud);
        }
    }
}
