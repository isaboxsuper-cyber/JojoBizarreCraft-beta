package com.jojomod.client;

import com.jojomod.JojoMod;
import com.jojomod.entity.ZeppeliEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Zeppeli: corpo humanoide com a skin nova (128x128) e o chapeu dele modelado na cabeca. */
public class ZeppeliRenderer extends HumanoidMobRenderer<ZeppeliEntity, HumanoidModel<ZeppeliEntity>> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(JojoMod.MOD_ID, "zeppeli"), "main");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(JojoMod.MOD_ID, "textures/entity/zeppeli.png");

    public ZeppeliRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(LAYER)), 0.5F);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition head = mesh.getRoot().getChild("head");
        // copa e aba do chapeu (UV na regiao 64+ da textura 128x128)
        head.addOrReplaceChild("hat_crown", CubeListBuilder.create().texOffs(64, 0)
                .addBox(-4.0F, -13.0F, -4.0F, 8.0F, 7.0F, 8.0F, new CubeDeformation(0.25F)), PartPose.ZERO);
        head.addOrReplaceChild("hat_brim", CubeListBuilder.create().texOffs(64, 16)
                .addBox(-5.0F, -6.0F, -5.0F, 10.0F, 1.0F, 10.0F, new CubeDeformation(0.15F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ResourceLocation getTextureLocation(ZeppeliEntity entity) {
        return TEXTURE;
    }
}
