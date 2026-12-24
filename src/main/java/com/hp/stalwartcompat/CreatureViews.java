package com.hp.stalwartcompat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.HashMap;
import com.mojang.math.Axis;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class CreatureViews {
    private static ResourceLocation skin(String name) {
        return ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/" + name + ".png");
    }

    static void register(IEventBus bus, Map<String, LocalGeometry.Mesh> meshes) {
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            for (String id : Catalog.GEAR) if (id.endsWith("_shield"))
                net.minecraft.client.renderer.item.ItemProperties.register(Inhabitants.item(id), ResourceLocation.withDefaultNamespace("blocking"),
                        (stack, level, player, seed) -> player != null && player.isUsingItem() && player.getUseItem() == stack ? 1 : 0);
        }));
        bus.addListener((net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) -> {
            event.registerSpriteSet(Ailments.ANCIENT_FLAME.get(), net.minecraft.client.particle.FlameParticle.Provider::new);
            event.registerSpriteSet(Ailments.SPORE_DUST.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new SporeDust(level, x, y, z, dx, dy, dz, sprites));
        });
        bus.addListener((RegisterClientExtensionsEvent event) -> {
            for (String name : java.util.List.of("tungsten_helmet", "warted_tungsten_helmet", "chorundum_armor_helmet")) {
                var helmet = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Catalog.NS, name));
                event.registerItem(new Helmet(meshes.get(name.startsWith("chorundum") ? "chorundum_helmet" : "tungsten_helmet")), helmet);
            }
        });
        bus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) ->
                event.register(Teleporter.MENU.get(), PortalScreen::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            Inhabitants.OTHER_SHOTS.values().forEach(type -> event.registerEntityRenderer(type.get(), ThrownItemRenderer::new));
            event.registerEntityRenderer(Inhabitants.CLOUD.get(), NoopRenderer::new);
            event.registerEntityRenderer(Inhabitants.BOTTLE.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(Inhabitants.ROUND.get(), ctx -> new Cannonball(ctx, meshes.get("tnt_pr")));
            event.registerEntityRenderer(Inhabitants.LEVITATION.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(Inhabitants.FLAME.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(Inhabitants.CANNON.get(), ctx -> new Turret(ctx, meshes.get("shulker_cannon")));
            event.registerEntityRenderer(Inhabitants.GIDDY.get(), ctx -> new View<>(ctx, "entities/giddy_blaze", meshes.get("giddyblaze"), null));
            event.registerEntityRenderer(Inhabitants.WITHER.get(), ctx -> new View<>(ctx, "entities/incomplete_wither", meshes.get("incompletewither"), null));
            event.registerEntityRenderer(Inhabitants.COCOON.get(), ctx -> new View<>(ctx, "entities/nether_wart_cocoon", meshes.get("netherwartcocoon"), null));
            event.registerEntityRenderer(Inhabitants.GHAST.get(), ctx -> new View<>(ctx, "entities/awful_ghast", meshes.get("awfulghast"), null));
            event.registerEntityRenderer(Inhabitants.REINFORCED.get(), ctx -> new View<>(ctx, "entities/renforced_blaze", meshes.get("reinforcedblaze"), null));
            event.registerEntityRenderer(Inhabitants.KEEPER.get(), ctx -> new View<>(ctx, "entities/nether_keeper", meshes.get("netherkeeper"), null));
            event.registerEntityRenderer(Inhabitants.PROPULK.get(), ctx -> new View<>(ctx, "entities/propulk", meshes.get("propulk"), null));
            event.registerEntityRenderer(Inhabitants.SHELL.get(), ctx -> new View<>(ctx, "entities/shelterer", meshes.get("shelterer"), "entities/shelterer_glow"));
            event.registerEntityRenderer(Inhabitants.EXPOSED.get(), ctx -> new View<>(ctx, "entities/shelterer", meshes.get("shelterer_without_armor"), null));
        });
    }

    private static final class SporeDust extends net.minecraft.client.particle.TextureSheetParticle {
        private final net.minecraft.client.particle.SpriteSet frames;
        SporeDust(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz, net.minecraft.client.particle.SpriteSet sprites) {
            super(level, x, y, z);
            frames = sprites;
            xd = dx;
            yd = dy + 0.012;
            zd = dz;
            gravity = 0.018F;
            lifetime = 16 + random.nextInt(9);
            setSpriteFromAge(frames);
        }
        @Override public void tick() {
            super.tick();
            setSpriteFromAge(frames);
        }
        @Override public net.minecraft.client.particle.ParticleRenderType getRenderType() {
            return net.minecraft.client.particle.ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    private static final class Helmet implements IClientItemExtensions {
        private final HumanoidModel<LivingEntity> model;
        Helmet(LocalGeometry.Mesh data) {
            var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            mesh.getRoot().addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
            model = new HumanoidModel<>(bake(mesh, data));
        }
        @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
                EquipmentSlot slot, HumanoidModel<?> original) {
            return slot == EquipmentSlot.HEAD ? model : original;
        }
    }

    private static final class View<T extends Mob> extends MobRenderer<T, Body<T>> {
        private final ResourceLocation texture;

        View(EntityRendererProvider.Context ctx, String name, LocalGeometry.Mesh mesh, String glow) {
            super(ctx, new Body<>(bake(new MeshDefinition(), mesh)), name.endsWith("propulk") ? 0.3F : 0.5F);
            texture = skin(name);
            if (glow != null) {
                var light = RenderType.eyes(skin(glow));
                addLayer(new EyesLayer<T, Body<T>>(this) {
                    @Override public RenderType renderType() { return light; }
                });
            }
        }
        @Override public ResourceLocation getTextureLocation(T entity) { return texture; }
        @Override protected void scale(T entity, PoseStack stack, float tick) {
            if (entity.isBaby()) stack.scale(0.5F, 0.5F, 0.5F);
        }
    }

    private static final class Body<T extends Mob> extends HierarchicalModel<T> {
        private final ModelPart parts;
        Body(ModelPart parts) { this.parts = parts; }
        @Override public ModelPart root() { return parts; }
        @Override public void setupAnim(T mob, float walk, float strength, float age, float yaw, float pitch) {
            String face = parts.hasChild("head") ? "head" : parts.hasChild("Ghast") ? "Ghast" : "bone";
            if (parts.hasChild(face) && mob.getType() != Inhabitants.EXPOSED.get()) {
                var pivot = parts.getChild(face);
                pivot.yRot = pivot.getInitialPose().yRot + yaw * Mth.DEG_TO_RAD;
                pivot.xRot = pivot.getInitialPose().xRot + pitch * Mth.DEG_TO_RAD;
            }
            if (parts.hasChild("shield")) parts.getChild("shield").yRot = age * 0.05F;
            float stride = Mth.cos(walk * 0.6662F) * strength;
            animate("leftleg", stride);
            animate("rightleg", -stride);
            animate("leftarm", -stride - attackTime * 1.4F);
            animate("rightarm", stride - attackTime * 1.4F);
            animate("leftLeg", stride);
            animate("rightLeg", -stride);
            animate("rightArm", stride - attackTime * 1.4F);
        }
        private void animate(String part, float delta) {
            if (!parts.hasChild(part)) return;
            var limb = parts.getChild(part);
            limb.xRot = limb.getInitialPose().xRot + delta;
        }
    }

    private static ModelPart bake(MeshDefinition mesh, LocalGeometry.Mesh data) {
        var parents = new HashMap<Integer, PartDefinition>();
        parents.put(-1, mesh.getRoot());
        for (var part : data.parts()) {
            var cubes = CubeListBuilder.create();
            for (var box : part.boxes()) {
                cubes.texOffs(box.u(), box.v()).mirror(box.mirror()).addBox(box.x(), box.y(), box.z(), box.width(),
                        box.height(), box.depth(), new CubeDeformation(box.inflate()));
            }
            var pivot = PartPose.offsetAndRotation(part.x(), part.y(), part.z(), part.pitch(), part.yaw(), part.roll());
            parents.put(part.index(), parents.get(part.parent()).addOrReplaceChild(part.name(), cubes, pivot));
        }
        return LayerDefinition.create(mesh, data.width(), data.height()).bakeRoot();
    }

    private static final class Cannonball extends EntityRenderer<Shot> {
        private final ResourceLocation texture = skin("entities/tnt_pr");
        private final ModelPart tnt;
        Cannonball(EntityRendererProvider.Context ctx, LocalGeometry.Mesh data) {
            super(ctx);
            tnt = bake(new MeshDefinition(), data);
        }
        @Override public ResourceLocation getTextureLocation(Shot shot) { return texture; }
        @Override public void render(Shot shot, float yaw, float tick, PoseStack poses, MultiBufferSource buffers, int light) {
            poses.pushPose();
            // 炮弹网格中心在局部坐标的第 30 单位，先移至飞行轴再按实体角度旋转。
            poses.translate(0, shot.getBbHeight() / 2, 0);
            poses.mulPose(Axis.YP.rotationDegrees(180-yaw));
            poses.mulPose(Axis.XP.rotationDegrees(Mth.lerp(tick, shot.xRotO, shot.getXRot())));
            poses.scale(-1, -1, 1);
            poses.translate(0, -30.0 / 16, 0);
            tnt.render(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
            poses.popPose();
            super.render(shot, yaw, tick, poses, buffers, light);
        }
    }

    private static final class Turret extends EntityRenderer<Artillery> {
        private final ModelPart base;
        private final ResourceLocation texture = skin("entities/shulker_cannon");
        Turret(EntityRendererProvider.Context ctx, LocalGeometry.Mesh data) {
            super(ctx);
            base = bake(new MeshDefinition(), data);
            shadowRadius = 0.5F;
        }
        @Override public ResourceLocation getTextureLocation(Artillery entity) { return texture; }
        @Override public void render(Artillery cannon, float yaw, float tick, PoseStack poses, MultiBufferSource buffers, int light) {
            poses.pushPose();
            poses.translate(0, 1.5, 0);
            poses.mulPose(Axis.YP.rotationDegrees(180-yaw));
            poses.scale(-1,-1,1);
            var barrel = base.getChild("chest").getChild("cannon");
            barrel.xRot = barrel.getInitialPose().xRot + cannon.getXRot()*Mth.DEG_TO_RAD;
            float wheel = cannon.wheelRotation(tick);
            base.getChild("wheels").xRot = wheel;
            base.getChild("wheels2").xRot = wheel;
            base.render(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
            poses.popPose();
            super.render(cannon, yaw, tick, poses, buffers, light);
        }
    }
}
