package com.jojomod.client;

import com.jojomod.JojoMod;
import com.jojomod.entity.StandEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Renderiza o Stand a partir do .bbmodel (varias texturas), com animacoes feitas em codigo. */
public class StandRenderer extends EntityRenderer<StandEntity> {
    private static final Map<String, BbModel> CACHE = new HashMap<>();
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final float MODEL_SCALE = 0.92F;

    public StandRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    private static BbModel model(String id) {
        if (!CACHE.containsKey(id)) CACHE.put(id, BbModel.load(id));
        return CACHE.get(id);
    }

    private static ResourceLocation tex(String id, int i) {
        return ResourceLocation.fromNamespaceAndPath(JojoMod.MOD_ID, "textures/entity/stands/" + id + "_" + i + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(StandEntity e) {
        return tex(e.standId(), 0);
    }

    @Override
    public boolean shouldRender(StandEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        if (TimeStopFx.hideOriginal(e)) return false;
        return true;
    }

    // =================== POSE ===================
    private static final class Pose {
        final Map<String, float[]> rot = new HashMap<>();
        float dist, lateral, yOff, alpha = 1F, scale = 1F, yawBlend;
        float lookBlend = 0F, lookReach = 0F; // posicao na direcao do olhar (soco / bloqueio)
        boolean ghostArms = false;
        float ghostTime = 0F;
        boolean remote = false;

        float[] r(String k) { return rot.computeIfAbsent(k, x -> new float[3]); }

        void set(String k, float rx, float ry, float rz) {
            float[] a = r(k);
            a[0] = rx; a[1] = ry; a[2] = rz;
        }

        void mix(String k, float rx, float ry, float rz, float w) {
            float[] a = r(k);
            a[0] = Mth.lerp(w, a[0], rx);
            a[1] = Mth.lerp(w, a[1], ry);
            a[2] = Mth.lerp(w, a[2], rz);
        }
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

    private static Pose compute(StandEntity e, Player owner, float pt) {
        Pose p = new Pose();
        float t = e.tickCount + pt;

        float f = Mth.lerp(pt, e.fPrev, e.f);
        float s = Mth.lerp(pt, e.sPrev, e.s);
        float speed = Mth.sqrt(f * f + s * s);
        float moving = Mth.clamp(speed / 0.2F, 0F, 1.4F);
        float fn = Mth.clamp(f / 0.22F, -1F, 1.6F);
        float sn = Mth.clamp(s / 0.22F, -1F, 1F);
        boolean sprint = owner.isSprinting();
        boolean crouch = owner.isCrouching();
        float cw = Mth.lerp(pt, e.cbPrev, e.cb);
        float bob = Mth.sin(t * 0.12F);
        float wave = Mth.sin(t * 0.15F);

        float headYaw = Mth.rotLerp(pt, owner.yHeadRotO, owner.yHeadRot);
        float bodyYaw = Mth.rotLerp(pt, owner.yBodyRotO, owner.yBodyRot);
        float pitch = Mth.lerp(pt, owner.xRotO, owner.getXRot());
        float headRel = Mth.clamp(Mth.wrapDegrees(bodyYaw - headYaw), -70F, 70F);

        // ----- postura base: FLUTUANDO, reagindo a frente / tras / lados / cima / baixo -----
        float fwdAmt = Mth.clamp(fn, 0F, 1.4F);
        float backAmt = Mth.clamp(-fn, 0F, 1F);
        float sideAmt = Mth.clamp(sn, -1F, 1F);
        float vy = Mth.clamp(Mth.lerp(pt, e.vPrev, e.v) / 0.4F, -1F, 1F);
        float up = Math.max(0F, vy), down = Math.max(0F, -vy);

        // frente: inclina para a frente (suave); tras: recua o tronco; cima/baixo: arqueia
        float lean = -6F - 20F * fwdAmt + 12F * backAmt - (sprint ? 6F : 0F) - (crouch ? 8F : 0F)
                + 8F * down - 5F * up;
        p.set("waist", lean, 0F, -14F * sideAmt);
        p.set("head", -pitch * 0.9F - lean * 0.6F, headRel, 3F * sideAmt);

        // pernas acompanham o movimento: arrastam para tras ao avancar, vao a frente ao recuar
        float trail = -(6F + 24F * fwdAmt) + 14F * backAmt - 10F * up + 12F * down;
        float spread = 3F + 8F * Math.abs(sideAmt);
        p.set("right_leg", trail + wave * 4F, 0F, spread + (sideAmt > 0F ? 6F * sideAmt : 0F));
        p.set("left_leg", trail - wave * 4F, 0F, -spread + (sideAmt < 0F ? 6F * sideAmt : 0F));

        // bracos: para tras ao avancar, para a frente ao recuar, erguidos ao subir
        float armBack = 14F - 38F * fwdAmt + 22F * backAmt - (sprint ? 8F : 0F) + 18F * up + 10F * down;
        p.set("right_arm", armBack + Mth.sin(t * 0.1F) * 4F, 0F, 9F + 6F * Math.abs(sideAmt) + 8F * down);
        p.set("left_arm", armBack - Mth.sin(t * 0.1F) * 4F, 0F, -9F - 6F * Math.abs(sideAmt) - 8F * down);

        p.dist = -0.95F - Mth.clamp(f * 2.0F, -0.35F, 0.35F);
        p.lateral = 0.8F - Mth.clamp(s * 2.0F, -0.3F, 0.3F);
        p.yOff = 0.35F + bob * 0.05F - (crouch ? 0.2F : 0F) + 0.18F * up - 0.12F * down;

        // ----- modo de combate: guarda levantada, mais perto -----
        if (cw > 0.01F) {
            p.mix("waist", -12F, 0F, 0F, cw);
            p.mix("right_arm", 58F + bob * 3F, 18F, 5F, cw);
            p.mix("left_arm", 58F - bob * 3F, -18F, -5F, cw);
            p.mix("right_leg", -14F, 0F, 9F, cw);
            p.mix("left_leg", -14F, 0F, -9F, cw);
            p.dist = Mth.lerp(cw, p.dist, -0.2F);
            p.lateral = Mth.lerp(cw, p.lateral, 0.6F);
        }

        float front = 0F;
        float frontDist = 2.0F;
        float frontUp = p.yOff;

        // ----- bloqueio segurando o botao direito: guarda a frente, na direcao do olhar -----
        float bkw = Mth.lerp(pt, e.bkPrev, e.bk);
        if (bkw > 0.01F) {
            float bw = smooth(bkw);
            p.mix("right_arm", 84F, 36F, 0F, bw);
            p.mix("left_arm", 84F, -36F, 0F, bw);
            p.mix("waist", -8F, 0F, 0F, bw);
            front = Math.max(front, bw * 0.85F);
            p.lookBlend = Math.max(p.lookBlend, bw);
            p.lookReach = 1.9F;
        }

        // ----- acao (habilidades / bloqueio) -----
        int act = e.action();
        if (act != StandEntity.ACT_NONE) {
            float a = e.actionAge + pt;
            int total = e.actionTicks();
            float w = Mth.clamp(a / 3F, 0F, 1F) * Mth.clamp((total - a) / 4F, 0F, 1F);
            switch (act) {
                case StandEntity.ACT_BARRAGE -> {
                    float ph = a * 1.57F;
                    p.mix("right_arm", 92F * Math.max(0F, Mth.sin(ph)), 0F, 3F, w);
                    p.mix("left_arm", 92F * Math.max(0F, Mth.sin(ph + Mth.PI)), 0F, -3F, w);
                    p.mix("waist", -14F, 12F * Mth.sin(ph), 0F, w);
                    p.mix("head", p.r("head")[0] + 8F, p.r("head")[1], 0F, w);
                    front = Math.max(front, w);
                    if (w > 0.25F) {
                        p.ghostArms = true;
                        p.ghostTime = a;
                    }
                }
                case StandEntity.ACT_HEAVY -> {
                    float armX = a < 5F ? Mth.lerp(a / 5F, 0F, -55F) : Mth.lerp(smooth((a - 5F) / 2.5F), -55F, 108F);
                    float relax = smooth((a - 10F) / 4F);
                    armX = Mth.lerp(relax, armX, 20F);
                    float twist = a < 5F ? Mth.lerp(a / 5F, 0F, -22F) : Mth.lerp(smooth((a - 5F) / 2.5F), -22F, 24F);
                    p.mix("right_arm", armX, -6F, 0F, 1F);
                    p.mix("left_arm", 20F, -10F, -8F, 0.6F);
                    p.mix("waist", -10F, twist * (1F - relax), 0F, 1F);
                    front = Math.max(front, smooth(a / 4F) * (1F - relax * 0.6F));
                }
                case StandEntity.ACT_THRUST -> {
                    float ext = Mth.clamp(a / 4F, 0F, 1F);
                    p.mix("right_arm", 92F * ext, 0F, 0F, w);
                    p.mix("left_arm", -15F, 0F, -10F, w);
                    p.mix("waist", -10F, 12F, 0F, w);
                    front = Math.max(front, w);
                }
                case StandEntity.ACT_SPREAD -> {
                    p.mix("right_arm", 20F, 0F, 78F, w);
                    p.mix("left_arm", 20F, 0F, -78F, w);
                    p.mix("head", 15F, 0F, 0F, w);
                    p.mix("waist", 6F, 0F, 0F, w);
                    front = Math.max(front, w);
                }
                case StandEntity.ACT_POSE -> {
                    p.mix("right_arm", 88F, 0F, -8F, w);
                    p.mix("left_arm", 150F, 0F, -25F, w);
                    p.mix("waist", 6F, 0F, 0F, w);
                    front = Math.max(front, w * 0.8F);
                }
                case StandEntity.ACT_TIMESTOP -> {
                    // pose de Za Warudo: livre no ar, a frente do usuario, nao colado nele
                    float wt = Mth.clamp(a / 6F, 0F, 1F) * Mth.clamp((total - a) / 6F, 0F, 1F);
                    p.mix("right_arm", 92F, 0F, -6F, wt);
                    p.mix("left_arm", 150F, 0F, -28F, wt);
                    p.mix("waist", 8F, 0F, 0F, wt);
                    p.mix("head", -8F, p.r("head")[1], 0F, wt);
                    p.mix("right_leg", -6F, 0F, 6F, wt);
                    p.mix("left_leg", -6F, 0F, -6F, wt);
                    front = Math.max(front, wt);
                    frontDist = 3.2F;
                    frontUp = 0.6F + bob * 0.08F;
                }
                case StandEntity.ACT_GRAB -> {
                    p.mix("right_arm", 70F + 10F * Mth.sin(a * 0.8F), 0F, 10F, w);
                    p.mix("left_arm", -10F, 0F, -5F, w);
                    front = Math.max(front, w * 0.7F);
                }
                case StandEntity.ACT_PUNCH -> {
                    float sw = Mth.sin(Mth.clamp(a / Math.max(1F, total), 0F, 1F) * Mth.PI);
                    boolean right = (e.punchCounter & 1) == 0;
                    p.mix(right ? "right_arm" : "left_arm", 100F, right ? -8F : 8F, 0F, smooth(sw * 2.2F));
                    p.mix(right ? "left_arm" : "right_arm", 30F, 0F, right ? -10F : 10F, smooth(sw * 1.5F) * 0.6F);
                    p.mix("waist", -14F, right ? 18F : -18F, 0F, smooth(sw * 1.5F));
                    front = Math.max(front, smooth(sw * 2.4F));
                    p.lookBlend = Math.max(p.lookBlend, smooth(sw * 2.2F));
                    p.lookReach = e.reach();
                }
                case StandEntity.ACT_BLOCK -> {
                    p.mix("right_arm", 82F, 38F, 0F, w);
                    p.mix("left_arm", 82F, -38F, 0F, w);
                    p.mix("waist", -8F, 0F, 0F, w);
                    front = Math.max(front, w * 0.8F);
                }
                default -> { }
            }
        }
        p.dist = Mth.lerp(front, p.dist, frontDist);
        p.lateral = Mth.lerp(front, p.lateral, 0F);
        p.yOff = Mth.lerp(front, p.yOff, frontUp);
        p.yawBlend = front;

        // ----- voo livre (Stand a distancia) -----
        if (e.remote()) {
            p.remote = true;
            p.set("waist", -55F, 0F, 0F);
            p.set("head", 35F, 0F, 0F);
            p.set("right_arm", 60F, 0F, 8F);
            p.set("left_arm", 60F, 0F, -8F);
            p.set("right_leg", -30F + wave * 5F, 0F, 3F);
            p.set("left_leg", -30F - wave * 5F, 0F, -3F);
        }

        // ----- aparecer / sumir: sai de dentro do jogador, meio transparente -----
        int ph = e.phase();
        float pe = Mth.clamp((e.phaseAge + pt) / StandEntity.APPEAR_TICKS, 0F, 1F);
        float ka = ph == StandEntity.PHASE_APPEAR ? pe : ph == StandEntity.PHASE_DISAPPEAR ? 1F - pe : 1F;
        float k = smooth(ka);
        p.dist = Mth.lerp(k, 0.0F, p.dist);
        p.lateral = Mth.lerp(k, 0.0F, p.lateral);
        p.yOff = Mth.lerp(k, 0.15F, p.yOff);
        p.scale = Mth.lerp(k, 0.72F, 1F);
        p.alpha = 0.35F + 0.65F * smooth((ka - 0.65F) / 0.35F);
        return p;
    }

    // =================== RENDER ===================
    @Override
    public void render(StandEntity entity, float entityYaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        Player owner = entity.ownerPlayer();
        if (owner == null || owner.isSpectator()) return;
        BbModel m = model(entity.standId());
        if (m == null) return;

        Minecraft mc = Minecraft.getInstance();
        boolean armsOnly = false;
        boolean firstPerson = owner == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();

        Pose pose = compute(entity, owner, pt);

        double ex = Mth.lerp((double) pt, entity.xo, entity.getX());
        double ey = Mth.lerp((double) pt, entity.yo, entity.getY());
        double ez = Mth.lerp((double) pt, entity.zo, entity.getZ());
        double wx, wy, wz;
        float yaw;
        if (pose.remote) {
            wx = ex; wy = ey + 0.1; wz = ez;
            yaw = Mth.rotLerp(pt, entity.yRotO, entity.getYRot());
        } else {
            double ox = Mth.lerp((double) pt, owner.xo, owner.getX());
            double oy = Mth.lerp((double) pt, owner.yo, owner.getY());
            double oz = Mth.lerp((double) pt, owner.zo, owner.getZ());
            float bodyYaw = Mth.rotLerp(pt, owner.yBodyRotO, owner.yBodyRot);
            float headYaw = Mth.rotLerp(pt, owner.yHeadRotO, owner.yHeadRot);
            yaw = bodyYaw + Mth.wrapDegrees(headYaw - bodyYaw) * pose.yawBlend;
            double yr = yaw * DEG;
            double fx = -Math.sin(yr), fz = Math.cos(yr);
            double rx = -Math.cos(yr), rz = -Math.sin(yr);
            wx = ox + fx * pose.dist + rx * pose.lateral;
            wy = oy + pose.yOff;
            wz = oz + fz * pose.dist + rz * pose.lateral;

            if (pose.lookBlend > 0.001F) {
                // vai na direcao do olhar ate o alcance, parando antes de atravessar paredes
                Vec3 eye = new Vec3(ox, oy + owner.getEyeHeight(), oz);
                Vec3 look = owner.getViewVector(pt);
                double d = pose.lookReach;
                if (mc.level != null) {
                    net.minecraft.world.phys.BlockHitResult hr = mc.level.clip(new net.minecraft.world.level.ClipContext(
                            eye, eye.add(look.scale(d)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, owner));
                    if (hr.getType() != net.minecraft.world.phys.HitResult.Type.MISS) d = Math.min(d, hr.getLocation().distanceTo(eye) + 0.1);
                }
                double bd = Math.max(0.5, d - 0.6);
                double bx = eye.x + look.x * bd, by = eye.y + look.y * bd - 1.0, bz = eye.z + look.z * bd;
                by = Math.max(by, oy - 0.3);
                double kk = Mth.clamp(pose.lookBlend, 0F, 1F);
                wx = Mth.lerp(kk, wx, bx);
                wy = Mth.lerp(kk, wy, by);
                wz = Mth.lerp(kk, wz, bz);
            } else if (pose.dist > 0.5F && mc.level != null) {
                // acoes a frente: nunca atravessa paredes
                Vec3 from = new Vec3(ox, oy + 1.0, oz);
                Vec3 to = new Vec3(wx, wy + 1.0, wz);
                net.minecraft.world.phys.BlockHitResult hr = mc.level.clip(new net.minecraft.world.level.ClipContext(
                        from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, owner));
                if (hr.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    double tot = from.distanceTo(to);
                    double k2 = tot < 1.0E-4 ? 0 : Math.max(0.0, hr.getLocation().distanceTo(from) - 0.4) / tot;
                    wx = ox + (wx - ox) * k2;
                    wz = oz + (wz - oz) * k2;
                }
            }
        }

        // 1a pessoa: o Stand fica transparente quando esta MUITO perto da camera / bem a frente do jogador
        // (nao muda na posicao de descanso, atras do jogador, nem longe a frente)
        if (firstPerson && !pose.remote) pose.alpha *= firstPersonFade(mc, wx, wy + 0.9, wz);

        ps.pushPose();
        ps.translate(wx - ex, wy - ey, wz - ez);
        ps.mulPose(Axis.YP.rotationDegrees(180F - yaw));
        float sc = MODEL_SCALE * pose.scale / 16F;
        ps.scale(sc, sc, sc);

        Sink sink = new Sink(m.textureCount);
        collectNode(m.root, ps, pose.rot, sink, pose.alpha, armsOnly);
        if (pose.ghostArms) collectGhostArms(m, ps, pose, sink, armsOnly);
        ps.popPose();

        net.minecraft.world.level.block.state.BlockState held = entity.held();
        if (held != null && pose.alpha > 0.6F) {
            ps.pushPose();
            ps.translate(wx - ex, wy - ey, wz - ez);
            ps.mulPose(Axis.YP.rotationDegrees(180F - yaw));
            ps.translate(0.0, 1.2 + Mth.sin((entity.tickCount + pt) * 0.12F) * 0.04, -0.85);
            ps.scale(0.6F, 0.6F, 0.6F);
            ps.translate(-0.5, -0.25, -0.5);
            mc.getBlockRenderer().renderSingleBlock(held, ps, buffers, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }

        for (int ti = 0; ti < sink.batches.length; ti++) {
            List<float[]> b = sink.batches[ti];
            if (b.isEmpty()) continue;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex(entity.standId(), ti)));
            for (float[] v : b) {
                vc.addVertex(v[0], v[1], v[2])
                        .setColor(1F, 1F, 1F, v[8])
                        .setUv(v[3], v[4])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(v[5], v[6], v[7]);
            }
        }
    }

    /** Tem modelo para mostrar na tela de status? */
    public static boolean hasPreview(String standId) {
        return model(standId) != null;
    }

    /** Desenha o Stand em uma tela (GUI): (cx, cy) = pes do Stand, size = pixels por bloco. */
    public static void renderPreview(net.minecraft.client.gui.GuiGraphics g, String standId, int cx, int cy, float size, float yaw) {
        BbModel m = model(standId);
        if (m == null) return;
        Pose pose = new Pose();
        pose.set("waist", -10F, 0F, 0F);
        pose.set("right_arm", 52F, 16F, 6F);
        pose.set("left_arm", 52F, -16F, -6F);
        pose.set("right_leg", -12F, 0F, 8F);
        pose.set("left_leg", -12F, 0F, -8F);

        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150.0);
        ps.scale(size, size, -size);
        ps.mulPose(Axis.ZP.rotationDegrees(180F));
        ps.mulPose(Axis.YP.rotationDegrees(180F - yaw));
        float sc = MODEL_SCALE / 16F;
        ps.scale(sc, sc, sc);

        Sink sink = new Sink(m.textureCount);
        collectNode(m.root, ps, pose.rot, sink, 1F, false);
        ps.popPose();

        com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
        MultiBufferSource.BufferSource buffers = g.bufferSource();
        for (int ti = 0; ti < sink.batches.length; ti++) {
            List<float[]> b = sink.batches[ti];
            if (b.isEmpty()) continue;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex(standId, ti)));
            for (float[] v : b) {
                vc.addVertex(v[0], v[1], v[2])
                        .setColor(1F, 1F, 1F, 1F)
                        .setUv(v[3], v[4])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(15728880)
                        .setNormal(v[5], v[6], v[7]);
            }
        }
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
    }

    /** 1.0 = opaco; cai ate ~0.15 quando o corpo do Stand esta colado na frente da camera. */
    private static float firstPersonFade(Minecraft mc, double cx, double cy, double cz) {
        net.minecraft.client.Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 cp = cam.getPosition();
        org.joml.Vector3f look = cam.getLookVector();
        double vx = cx - cp.x, vy = cy - cp.y, vz = cz - cp.z;
        double fwd = vx * look.x + vy * look.y + vz * look.z;
        if (fwd <= 0.0) return 1F; // atras da camera (posicao de descanso)
        double px = vx - fwd * look.x, py = vy - fwd * look.y, pz = vz - fwd * look.z;
        double off = Math.sqrt(px * px + py * py + pz * pz);
        if (off > 1.3) return 1F; // fora da mira: nao atrapalha a visao
        float near = smooth((float) ((fwd - 0.4) / 1.4)); // 0 colado, 1 a partir de ~1.8 blocos
        float side = smooth((float) ((off - 0.5) / 0.8)); // fora do centro da tela volta a ficar opaco
        float a = 0.15F + 0.85F * near;
        return Mth.lerp(side, a, 1F);
    }

    // ---- coleta de quads ja transformados, agrupados por textura ----
    private static final class Sink {
        final List<float[]>[] batches;

        @SuppressWarnings("unchecked")
        Sink(int n) {
            batches = new List[Math.max(1, n)];
            for (int i = 0; i < batches.length; i++) batches[i] = new ArrayList<>();
        }
    }

    private static Quaternionf rot(float x, float y, float z) {
        return new Quaternionf().rotationXYZ(x * DEG, y * DEG, z * DEG);
    }

    private static void collectNode(BbModel.Node n, PoseStack ps, Map<String, float[]> anim, Sink sink, float alpha, boolean armsOnly) {
        ps.pushPose();
        ps.translate(n.ox, n.oy, n.oz);
        float[] a = anim.get(n.key);
        if (a != null) ps.mulPose(rot(a[0], a[1], a[2]));
        if (n.rx != 0F || n.ry != 0F || n.rz != 0F) ps.mulPose(rot(n.rx, n.ry, n.rz));
        ps.translate(-n.ox, -n.oy, -n.oz);

        if (!armsOnly || n.key.endsWith("arm")) {
            for (BbModel.Element el : n.elements) collectElement(el, ps, sink, alpha);
        }
        for (BbModel.Node c : n.children) collectNode(c, ps, anim, sink, alpha, armsOnly);
        ps.popPose();
    }

    private static void collectElement(BbModel.Element el, PoseStack ps, Sink sink, float alpha) {
        ps.pushPose();
        ps.translate(el.ox, el.oy, el.oz);
        if (el.rx != 0F || el.ry != 0F || el.rz != 0F) ps.mulPose(rot(el.rx, el.ry, el.rz));
        ps.translate(-el.ox, -el.oy, -el.oz);
        PoseStack.Pose last = ps.last();
        Vector3f pos = new Vector3f();
        Vector3f nor = new Vector3f();
        for (BbModel.Quad q : el.quads) {
            int ti = Math.min(Math.max(q.tex, 0), sink.batches.length - 1);
            last.normal().transform(q.nx, q.ny, q.nz, nor);
            nor.normalize();
            for (int i = 0; i < 4; i++) {
                last.pose().transformPosition(q.x[i], q.y[i], q.z[i], pos);
                sink.batches[ti].add(new float[]{pos.x, pos.y, pos.z, q.u[i], q.v[i], nor.x, nor.y, nor.z, alpha});
            }
        }
        ps.popPose();
    }

    // ---- ORA ORA estilo anime: varios bracos aparecem e socam ao mesmo tempo ----
    private static float rnd(int seed) {
        int x = seed * 374761393 + 668265263;
        x = (x ^ (x >>> 13)) * 1274126177;
        x ^= x >>> 16;
        return (x & 0xFFFF) / 65535F;
    }

    private void collectGhostArms(BbModel m, PoseStack ps, Pose pose, Sink sink, boolean armsOnly) {
        BbModel.Node rightArm = find(m.root, "right_arm");
        BbModel.Node leftArm = find(m.root, "left_arm");
        if (rightArm == null || leftArm == null) return;

        int count = 16;
        int bucket = (int) (pose.ghostTime * 0.9F);
        for (int i = 0; i < count; i++) {
            int seed = i * 131 + bucket * 17;
            boolean right = (i & 1) == 0;
            float punch = Math.max(0F, Mth.sin(pose.ghostTime * 1.57F + i * 1.3F));
            float tx = (rnd(seed) - 0.5F) * 38F;
            float ty = (rnd(seed + 1) - 0.35F) * 24F;
            float tz = -(5F + 20F * punch);

            Map<String, float[]> tmp = new HashMap<>();
            tmp.put(right ? "right_arm" : "left_arm",
                    new float[]{95F + (rnd(seed + 2) - 0.5F) * 28F, (rnd(seed + 3) - 0.5F) * 44F, (rnd(seed + 4) - 0.5F) * 16F});

            ps.pushPose();
            ps.translate(tx, ty, tz);
            collectNode(right ? rightArm : leftArm, ps, tmp, sink, pose.alpha * 0.6F, false);
            ps.popPose();
        }
    }

    private static BbModel.Node find(BbModel.Node n, String key) {
        if (n.key.equals(key)) return n;
        for (BbModel.Node c : n.children) {
            BbModel.Node r = find(c, key);
            if (r != null) return r;
        }
        return null;
    }
}
