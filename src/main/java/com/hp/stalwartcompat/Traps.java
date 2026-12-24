package com.hp.stalwartcompat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

final class Traps {
    static Block create(String id, Properties p) {
        return switch (id) {
            case "transient_block_close" -> new Gate(p.lightLevel(s -> 2), false);
            case "transient_block_open" -> new Gate(p.lightLevel(s -> 2).noCollision().noOcclusion(), true);
            case "soul_magma_bricks" -> new Block(p.mapColor(MapColor.TERRACOTTA_CYAN).lightLevel(s -> 1)) {
                @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity target) {
                    if (!level.isClientSide() && !target.isSteppingCarefully() && !target.fireImmune())
                        target.hurt(level.damageSources().hotFloor(), 1);
                }
            };
            case "igniter" -> new Block(p) {
                @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity target) {
                    if (level.isClientSide() || target.fireImmune()) return;
                    target.igniteForSeconds(4);
                    if (target instanceof LivingEntity living)
                        living.addEffect(new MobEffectInstance(Ailments.BURNING, 600));
                }
                @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
                    if (random.nextInt(5) == 0) level.addParticle(Ailments.ANCIENT_FLAME.get(),
                            pos.getX()+random.nextDouble(), pos.getY()+1.01, pos.getZ()+random.nextDouble(), 0, 0.03, 0);
                }
            };
            case "obsidian_striker" -> new Block(p.mapColor(MapColor.COLOR_BLACK).strength(50, 80000)) {
                @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                        Player player, InteractionHand hand, BlockHitResult hit) {
                    if (!stack.is(Items.TNT)) return InteractionResult.TRY_WITH_EMPTY_HAND;
                    if (!level.isClientSide() && !player.getCooldowns().isOnCooldown(stack)) {
                        player.getCooldowns().addCooldown(Items.TNT.getDefaultInstance(), 20);
                        stack.consume(1, player);
                        level.explode(null, pos.getX()+0.5, pos.getY()+9, pos.getZ()+0.5, 2.5F, Level.ExplosionInteraction.NONE);
                    }
                    return InteractionResult.SUCCESS;
                }
            };
            case "shruster" -> new Block(p.strength(2, 40).noOcclusion()) {
                private static final VoxelShape PAD = box(0, 0, 0, 16, 8, 16);
                @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                    return PAD;
                }
                @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity target, net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean precise) {
                    stepOn(level, pos, state, target);
                }
                @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity target) {
                    if (target.isSteppingCarefully() || target.getDeltaMovement().y > 0.1) return;
                    target.setDeltaMovement(0, 2, 0);
                    if (!level.isClientSide() && target instanceof LivingEntity living)
                        living.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.LEVITATION, 30, 1));
                    target.hurtMarked = true;
                }
            };
            case "pusher" -> new Pusher(p.noOcclusion());
            default -> throw new IllegalArgumentException(id);
        };
    }

    static final class Pusher extends Facing {
        Pusher(Properties p) { super(p); }
        @Override protected MapCodec<Pusher> codec() { return simpleCodec(Pusher::new); }

        @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity target) {
            Direction d = state.getValue(FACING);
            var v = target.getDeltaMovement();
            double speed = v.x * d.getStepX() + v.z * d.getStepZ();
            if (speed < 0.2) {
                double acceleration = Math.min(0.2, 0.2 - speed);
                target.push(acceleration * d.getStepX(), 0, acceleration * d.getStepZ());
            }
        }
    }

    abstract static class Facing extends HorizontalDirectionalBlock {
        Facing(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
    }

    private static final class Gate extends Block implements net.minecraft.world.level.block.EntityBlock {
        @Override public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Teleporter.GateBase(pos, state);
        }
        private static final VoxelShape CORE = box(5, 5, 5, 11, 11, 11);
        private final boolean open;
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return open ? CORE : super.getShape(state, level, pos, context);
        }
        Gate(Properties p, boolean open) {
            super(p);
            this.open = open;
        }

        private boolean adjacent(Level level, BlockPos pos) {
            Block other = Content.block("transient_block_open");
            for (Direction direction : Direction.values()) {
                var next = pos.relative(direction);
                if (level.hasChunkAt(next) && level.getBlockState(next).is(other)) return true;
            }
            return false;
        }

        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
            if (level.isClientSide() || oldState.is(this)) return;
            if (open) level.scheduleTick(pos, this, 60);
            else if (!oldState.is(Content.block("transient_block_open")) && (adjacent(level, pos) || level.hasNeighborSignal(pos)))
                level.scheduleTick(pos, this, 10);
        }

        @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, net.minecraft.world.level.redstone.Orientation from, boolean moving) {
            if (!level.isClientSide() && !open && (level.hasNeighborSignal(pos) || adjacent(level, pos)))
                level.scheduleTick(pos, this, 10);
        }

        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (open) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) {
                flip(server, pos);
                server.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1, 2);
            }
            return InteractionResult.SUCCESS;
        }

        @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (open) {
                if (level.hasNeighborSignal(pos) || !level.isUnobstructed(Content.block("transient_block_close").defaultBlockState(),
                        pos, CollisionContext.empty())) {
                    level.scheduleTick(pos, this, 10);
                    return;
                }
            } else if (!level.hasNeighborSignal(pos) && !adjacent(level, pos)) return;
            flip(level, pos);
        }

        private void flip(ServerLevel level, BlockPos pos) {
            var block = Content.block(open ? "transient_block_close" : "transient_block_open");
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.FLAME, pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5, 3, 0.2, 0.2, 0.2, 0);
        }
    }
}
