package com.hp.stalwartcompat;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Teleporter extends Traps.Facing implements EntityBlock {
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Catalog.NS);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Catalog.NS);
    private static final Supplier<BlockEntityType<Base>> BASE = ENTITIES.register("teleporter",
            () -> BlockEntityType.Builder.of(Base::new, Content.block("teleporter")).build(null));
    static final Supplier<MenuType<Menu>> MENU = MENUS.register("teleporter_gui",
            () -> new MenuType<>((id, inventory) -> new Menu(id, inventory, new SimpleContainer(1)), FeatureFlags.VANILLA_SET));
    private static final VoxelShape PAD = box(0, 0, 0, 16, 8, 16);

    static final class GateBase extends BlockEntity {
        private static final Supplier<BlockEntityType<GateBase>> OPEN = gate("transient_block_open");
        private static final Supplier<BlockEntityType<GateBase>> CLOSED = gate("transient_block_close");
        private static Supplier<BlockEntityType<GateBase>> gate(String id) {
            return ENTITIES.register(id, () -> BlockEntityType.Builder.of(GateBase::new, Content.block(id)).build(null));
        }
        GateBase(BlockPos pos, BlockState state) {
            super((state.is(Content.block("transient_block_open")) ? OPEN : CLOSED).get(), pos, state);
        }
    }

    static void register(IEventBus bus) {
        java.util.Objects.requireNonNull(GateBase.OPEN);
        ENTITIES.register(bus);
        MENUS.register(bus);
    }

    Teleporter(Properties properties) { super(properties); }
    @Override protected MapCodec<Teleporter> codec() { return simpleCodec(Teleporter::new); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Base(pos, state); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return PAD; }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        Containers.dropContentsOnDestroy(state, next, level, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Content.CORE.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && !player.isSpectator()) {
            var core = stack.getCount() == 1 ? stack : stack.split(1);
            CustomData.update(DataComponents.CUSTOM_DATA, core, tag -> {
                tag.putDouble("posX", pos.getX());
                tag.putDouble("posY", pos.getY());
                tag.putDouble("posZ", pos.getZ());
                tag.putString("dimension", level.dimension().location().toString());
            });
            if (core != stack) player.getInventory().placeItemBackInInventory(core);
            level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.5F, 1.6F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Base base) player.openMenu(base);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static BlockPos bound(CompoundTag tag) {
        if (!tag.contains("posX", Tag.TAG_ANY_NUMERIC) || !tag.contains("posY", Tag.TAG_ANY_NUMERIC)
                || !tag.contains("posZ", Tag.TAG_ANY_NUMERIC)) return null;
        double x = tag.getDouble("posX"), y = tag.getDouble("posY"), z = tag.getDouble("posZ");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || x != Math.rint(x) || y != Math.rint(y) || z != Math.rint(z)) return null;
        return BlockPos.containing(x, y, z);
    }

    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel server) || !entity.isAlive() || entity.isSpectator() || !entity.isShiftKeyDown()
                || entity.isPassenger() || entity.isVehicle() || !(level.getBlockEntity(pos) instanceof Base base)) return;
        long now = server.getGameTime();
        if (entity.getPersistentData().getLong("StalwartTeleportUntil") > now) return;
        ItemStack stack = base.getItem(0);
        if (!stack.is(Content.CORE.get())) return;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (data.contains("dimension") && !level.dimension().location().toString().equals(data.getString("dimension"))) return;
        var destination = bound(data);
        if (destination == null || destination.equals(pos) || !server.isInWorldBounds(destination)) return;
        Vec3 landing = Vec3.atBottomCenterOf(destination).add(0, 1.5, 0);
        var area = entity.getDimensions(Pose.STANDING).makeBoundingBox(landing)
                .minmax(entity.getBoundingBox().move(landing.subtract(entity.position()))).expandTowards(0, -1, 0);
        var border = level.getWorldBorder();
        if (area.maxY > level.getMaxBuildHeight() || !border.isWithinBounds(area.minX, area.minZ)
                || !border.isWithinBounds(area.maxX, area.maxZ)) return;
        var chunks = server.getChunkSource();
        var chunk = new ChunkPos(destination);
        if (chunks.getChunkNow(chunk.x, chunk.z) == null) {
            if (entity instanceof ServerPlayer && now % 5 == 0)
                chunks.addRegionTicket(TicketType.POST_TELEPORT, chunk, 0, entity.getId());
            return;
        }
        if (!server.getBlockState(destination).is(this) || server.getBlockCollisions(entity, area).iterator().hasNext()) return;
        var start = entity.position();
        entity.teleportTo(landing.x, landing.y, landing.z);
        if (entity.position().distanceToSqr(landing) > 0.01) return;
        entity.getPersistentData().putLong("StalwartTeleportUntil", now + Settings.PORTAL.get());
        for (var point : List.of(start, landing)) server.sendParticles(ParticleTypes.PORTAL, point.x, point.y, point.z,
                8, 0.25, 0.25, 0.25, 0);
        server.playSound(null, destination, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1, 1);
        if (!(entity instanceof Player player && player.isCreative())) entity.hurt(server.damageSources().magic(), 2);
    }

    static final class Core extends Item {
        Core() { super(new Properties()); }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            var pos = bound(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag());
            lines.add((pos == null ? Component.translatable("tooltip.stalwart_dungeons_modern_compat.unbound")
                    : Component.literal("[" + pos.toShortString() + "]")).withStyle(ChatFormatting.GRAY));
        }
    }

    static final class Base extends BaseContainerBlockEntity {
        private NonNullList<ItemStack> contents = NonNullList.withSize(1, ItemStack.EMPTY);
        Base(BlockPos pos, BlockState state) { super(BASE.get(), pos, state); }
        @Override protected Component getDefaultName() { return Component.translatable("block.stalwart_dungeons.teleporter"); }
        @Override protected NonNullList<ItemStack> getItems() { return contents; }
        @Override protected void setItems(NonNullList<ItemStack> items) { contents = items; }
        @Override public int getContainerSize() { return 1; }
        @Override public int getMaxStackSize() { return 1; }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == 0 && stack.is(Content.CORE.get()); }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.loadAdditional(tag, lookup);
            contents = NonNullList.withSize(1, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, contents, lookup);
        }
        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.saveAdditional(tag, lookup);
            ContainerHelper.saveAllItems(tag, contents, lookup);
        }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) { return new Menu(id, inv, this); }
    }

    static final class Menu extends AbstractContainerMenu {
        private final Container storage;
        private final Player owner;
        Menu(int id, Inventory inventory, Container storage) {
            super(MENU.get(), id);
            this.storage = storage;
            owner = inventory.player;
            addSlot(new Slot(storage, 0, 79, 39) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.is(Content.CORE.get()); }
                @Override public int getMaxStackSize() { return 1; }
            });
            for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
                addSlot(new Slot(inventory, 9 + row*9 + col, 8 + col*18, 84 + row*18));
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col*18, 142));
        }
        @Override public boolean stillValid(Player player) {
            return player == owner && player.isAlive() && (!(storage instanceof Base base)
                    || !base.isRemoved() && base.getLevel() == player.level() && player.level().hasChunkAt(base.getBlockPos()))
                    && storage.stillValid(player);
        }
        @Override public ItemStack quickMoveStack(Player player, int index) {
            if (index < 0 || index >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
            Slot slot = slots.get(index);
            var stack = slot.getItem();
            if (stack.isEmpty()) return ItemStack.EMPTY;
            var before = stack.copy();
            boolean moved;
            if (index == 0) moved = moveItemStackTo(stack, 1, slots.size(), true);
            else if (stack.is(Content.CORE.get()) && !slots.get(0).hasItem()) moved = moveItemStackTo(stack, 0, 1, false);
            else if (index <= 27) moved = moveItemStackTo(stack, 28, slots.size(), false);
            else moved = moveItemStackTo(stack, 1, 28, false);
            if (!moved || before.getCount() == stack.getCount()) return ItemStack.EMPTY;
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            slot.onTake(player, stack);
            return before;
        }
    }
}
