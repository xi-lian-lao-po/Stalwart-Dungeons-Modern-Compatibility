package com.hp.stalwartcompat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.HashMap;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class CreatureViews {
    // 旧版眼睛层使用加法混合。新版默认按透明度混合会令庇护者护盾几乎不可见。
    private static final RenderPipeline SHELL_GLOW = RenderPipelines.EYES.toBuilder()
            .withLocation(Identifier.fromNamespaceAndPath(StalwartDungeonsModernCompat.MOD_ID, "pipeline/shelterer_glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE)).build();

    private static Identifier skin(String name) {
        return Identifier.fromNamespaceAndPath(Catalog.NS, "textures/" + name + ".png");
    }

    static void register(IEventBus bus, Map<String, LocalGeometry.Mesh> meshes) {
        bus.addListener((RegisterRenderPipelinesEvent event) -> event.registerPipeline(SHELL_GLOW));
        bus.addListener((net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) -> {
            event.registerSpriteSet(Ailments.ANCIENT_FLAME.get(), net.minecraft.client.particle.FlameParticle.Provider::new);
            event.registerSpriteSet(Ailments.SPORE_DUST.get(), sprites -> (type, level, x, y, z, dx, dy, dz, random) ->
                    new SporeDust(level, x, y, z, dx, dy, dz, sprites));
        });
        bus.addListener((RegisterClientExtensionsEvent event) -> {
            for (String name : java.util.List.of("tungsten_helmet", "warted_tungsten_helmet", "chorundum_armor_helmet")) {
                var helmet = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(Catalog.NS, name));
                event.registerItem(new Helmet(name, meshes.get(name.startsWith("chorundum") ? "chorundum_helmet" : "tungsten_helmet")), helmet);
            }
        });
        bus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) ->
                event.register(Teleporter.MENU.get(), PortalScreen::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            Inhabitants.OTHER_SHOTS.values().forEach(type -> event.registerEntityRenderer(type.get(), ThrownItemRenderer::new));
            event.registerEntityRenderer(Inhabitants.CLOUD.get(), NoopRenderer::new);
            event.registerEntityRenderer(Inhabitants.BOTTLE.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(Inhabitants.ROUND.get(), ctx -> new Mechanical<>(ctx, "tnt_pr", meshes.get("tnt_pr")));
            event.registerEntityRenderer(Inhabitants.LEVITATION.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(Inhabitants.FLAME.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(Inhabitants.CANNON.get(), ctx -> new Mechanical<>(ctx, "shulker_cannon", meshes.get("shulker_cannon")));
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

    private static final class SporeDust extends net.minecraft.client.particle.SingleQuadParticle {
        private final net.minecraft.client.particle.SpriteSet frames;
        SporeDust(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz, net.minecraft.client.particle.SpriteSet sprites) {
            super(level, x, y, z, sprites.get(0, 1));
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
        @Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }

    private static final class Helmet implements IClientItemExtensions {
        private final HumanoidModel<HumanoidRenderState> model;
        private final Identifier texture;
        Helmet(String name, LocalGeometry.Mesh data) {
            var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            mesh.getRoot().getChild("head").addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
            model = new HumanoidModel<>(bake(mesh, data));
            texture = skin("entities/" + name.replace("_armor", "") + "_texture");
        }
        @Override public Model getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType type, Model original) {
            return model;
        }
        @Override public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type,
                EquipmentClientInfo.Layer layer, Identifier original) {
            return texture;
        }
    }

    private static final class BodyState extends LivingEntityRenderState {
        float attackTime;
    }

    private static final class View<T extends Mob> extends MobRenderer<T, BodyState, Body> {
        private final Identifier texture;

        View(EntityRendererProvider.Context ctx, String name, LocalGeometry.Mesh mesh, String glow) {
            super(ctx, new Body(bake(new MeshDefinition(), mesh)), name.endsWith("propulk") ? 0.3F : 0.5F);
            texture = skin(name);
            if (glow != null) {
                var light = RenderType.create("stalwart_shelterer_glow", RenderSetup.builder(SHELL_GLOW)
                        .withTexture("Sampler0", skin(glow)).sortOnUpload().createRenderSetup());
                addLayer(new EyesLayer<BodyState, Body>(this) {
                    @Override public RenderType renderType() { return light; }
                });
            }
        }
        @Override public BodyState createRenderState() { return new BodyState(); }
        @Override public void extractRenderState(T mob, BodyState state, float tick) {
            super.extractRenderState(mob, state, tick);
            state.attackTime = mob.getAttackAnim(tick);
        }
        @Override public Identifier getTextureLocation(BodyState state) { return texture; }
        @Override protected void scale(BodyState state, PoseStack stack) {
            if (state.isBaby) stack.scale(0.5F, 0.5F, 0.5F);
        }
    }

    private static final class Body extends EntityModel<BodyState> {
        Body(ModelPart parts) { super(parts); }
        @Override public void setupAnim(BodyState mob) {
            super.setupAnim(mob);
            ModelPart parts = root();
            float walk = mob.walkAnimationPos, strength = mob.walkAnimationSpeed, age = mob.ageInTicks;
            float yaw = mob.yRot, pitch = mob.xRot, attackTime = mob.attackTime;
            String face = parts.hasChild("head") ? "head" : parts.hasChild("Ghast") ? "Ghast" : "bone";
            if (parts.hasChild(face) && mob.entityType != Inhabitants.EXPOSED.get()) {
                var pivot = parts.getChild(face);
                pivot.yRot = pivot.getInitialPose().yRot() + yaw * Mth.DEG_TO_RAD;
                pivot.xRot = pivot.getInitialPose().xRot() + pitch * Mth.DEG_TO_RAD;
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
            if (!root().hasChild(part)) return;
            var limb = root().getChild(part);
            limb.xRot = limb.getInitialPose().xRot() + delta;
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

    private static final class ArtState extends EntityRenderState {
        float yaw, pitch, wheel;
    }

    private static final class ArtModel extends EntityModel<ArtState> {
        ArtModel(ModelPart root) { super(root); }
        @Override public void setupAnim(ArtState state) {
            super.setupAnim(state);
            if (state.entityType == Inhabitants.CANNON.get()) {
                var barrel = root().getChild("chest").getChild("cannon");
                barrel.xRot += state.pitch * Mth.DEG_TO_RAD;
                root().getChild("wheels").xRot = state.wheel;
                root().getChild("wheels2").xRot = state.wheel;
            }
        }
    }

    private static final class Mechanical<T extends Entity> extends EntityRenderer<T, ArtState> {
        private final Identifier texture;
        private final ArtModel model;

        Mechanical(EntityRendererProvider.Context ctx, String name, LocalGeometry.Mesh data) {
            super(ctx);
            texture = skin("entities/" + name);
            model = new ArtModel(bake(new MeshDefinition(), data));
            if (name.equals("shulker_cannon")) shadowRadius = 0.5F;
        }
        @Override public ArtState createRenderState() { return new ArtState(); }
        @Override public void extractRenderState(T entity, ArtState state, float tick) {
            super.extractRenderState(entity, state, tick);
            state.yaw = entity.getYRot(tick);
            state.pitch = entity.getXRot(tick);
            if (entity instanceof Artillery cannon) state.wheel = cannon.wheelRotation(tick);
        }
        @Override public void submit(ArtState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
            boolean shot = state.entityType == Inhabitants.ROUND.get();
            poses.pushPose();
            poses.translate(0, shot ? state.boundingBoxHeight / 2 : 1.5, 0);
            poses.mulPose(Axis.YP.rotationDegrees(180 - state.yaw));
            if (shot) poses.mulPose(Axis.XP.rotationDegrees(state.pitch));
            poses.scale(-1, -1, 1);
            // 炮弹网格中心位于局部坐标第 30 单位。
            if (shot) poses.translate(0, -30.0 / 16, 0);
            collector.order(0).submitModel(model, state, poses, texture, state.lightCoords,
                    OverlayTexture.NO_OVERLAY, state.outlineColor, null);
            poses.popPose();
            super.submit(state, poses, collector, camera);
        }
    }
}
