package com.hp.stalwartcompat;

import com.hp.stalwartcompat.world.SdDungeonPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class LegacyDungeons {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Catalog.NS);
    private record Layout(String feature, String trigger, String launcher, String template, int dx, int dy, int dz) {
        boolean place(ServerLevel server, BlockPos at) {
            var templateId = ResourceLocation.fromNamespaceAndPath(Catalog.NS, template);
            var structure = server.getStructureManager().get(templateId).orElse(null);
            if (structure == null) return false;
            var start = at.offset(dx, dy, dz);
            var end = start.offset(structure.getSize()).offset(-1, -1, -1);
            var border = server.getWorldBorder();
            if (server.isOutsideBuildHeight(start) || server.isOutsideBuildHeight(end)
                    || !border.isWithinBounds(start) || !border.isWithinBounds(end) || !server.hasChunksAt(start, end)) return false;
            return structure.placeInWorld(server, start, start, SdDungeonPiece.makeSettings(Rotation.NONE), server.random, 2);
        }
    }
    private static final Layout[] LAYOUTS = {
            new Layout("awful_dungeons", "awful_dungeons_spawn", "awful_dungeon_spawner", "awful_dungeon", -30, -7, -30),
            new Layout("keeping_castle", "keeping_castle_spawn", "keeping_castle_spawner", "keeping_castle", -17, -6, -32),
            new Layout("end_dungeon", "ender_globe_spawn", "end_dungeon_spawner", "shell_globe", -26, -18, -23)
    };

    static void register(IEventBus bus) {
        for (var layout : LAYOUTS) {
            FEATURES.register(layout.feature, () -> new Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
                @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
                    // 自然生成由分区结构负责，旧特征只在完整世界内执行，避免生成线程跨区块写入。
                    return context.level() instanceof ServerLevel server && layout.place(server, context.origin());
                }
            });
        }
        FEATURES.register(bus);
    }

    static final class Trigger extends Block {
        private final String id;
        Trigger(Properties properties, String id) { super(properties); this.id = id; }
        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
            if (level instanceof ServerLevel && !old.is(this)) level.scheduleTick(pos, this, 1);
        }
        @Override protected void tick(BlockState state, ServerLevel server, BlockPos pos, RandomSource random) {
            server.removeBlock(pos, false);
            for (var layout : LAYOUTS) if (layout.trigger.equals(id)) layout.place(server, pos);
        }
    }

    static final class Launcher extends Charged {
        private final String id;
        Launcher(String id) { super(new Properties().stacksTo(1)); this.id = id; }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return player.canUseGameMasterBlocks() ? super.use(level, player, hand) : InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        @Override void shoot(ServerLevel level, Player player, ItemStack stack) {
            if (!player.canUseGameMasterBlocks()) return;
            var shot = new Missile(Inhabitants.OTHER_SHOTS.get(id).get(), level);
            shot.setOwner(player);
            shot.setPos(player.getEyePosition());
            shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 2, 0);
            if (level.addFreshEntity(shot)) player.getCooldowns().addCooldown(this, 20);
        }
    }

    static final class Missile extends ThrowableItemProjectile {
        Missile(EntityType<? extends Missile> type, Level level) { super(type, level); }
        private String id() { return BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath().substring("projectile_".length()); }
        @Override protected Item getDefaultItem() {
            return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Catalog.NS, id()));
        }
        @Override protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (!(level() instanceof ServerLevel server) || isRemoved()) return;
            if (getOwner() instanceof Player p && p.canUseGameMasterBlocks() && p.level() == server) {
                for (var layout : LAYOUTS) if (layout.launcher.equals(id())) layout.place(server, BlockPos.containing(hit.getLocation()));
            }
            discard();
        }
    }
}
