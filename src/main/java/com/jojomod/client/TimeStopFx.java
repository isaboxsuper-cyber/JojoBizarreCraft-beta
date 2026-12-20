package com.jojomod.client;

import com.jojomod.JojoMod;
import com.jojomod.entity.StandEntity;
import com.jojomod.network.ClientState;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Efeitos do tempo parado:
 *  1) as cores sao invertidas por um instante;
 *  2) depois o mundo fica preto e branco, so o dono do tempo e o Stand dele mantem as cores;
 *  3) quem esta congelado nao mexe, nao vira a camera e nao interage.
 */
@EventBusSubscriber(modid = JojoMod.MOD_ID, value = Dist.CLIENT)
public class TimeStopFx {
    /** Duracao do flash de cores invertidas (ticks). */
    private static final int FLASH_TICKS = 12;

    /** true enquanto eu mesmo redesenho o dono/Stand coloridos (a copia original em cinza e escondida). */
    private static boolean colorPass = false;

    /** Esconde o desenho original (que seria cinza) do dono do tempo e do Stand dele: so a copia colorida aparece. */
    public static boolean hideOriginal(Entity e) {
        if (colorPass || chainFailed || !ClientState.timeStopped || ClientState.timeStopTicks < FLASH_TICKS) return false;
        if (ClientState.timeStopOwner == null) return false;
        if (e instanceof Player pl) return pl.getUUID().equals(ClientState.timeStopOwner);
        if (e instanceof StandEntity se) return ClientState.timeStopOwner.equals(se.ownerUuid());
        return false;
    }

    @SubscribeEvent
    public static void onRenderPlayer(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre event) {
        if (hideOriginal(event.getEntity())) event.setCanceled(true);
    }

    private static PostChain chain;
    private static boolean chainFailed = false;
    private static int chainW = -1, chainH = -1;

    // ---------- contador + trava de camera ----------
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientState.timeStopped) ClientState.timeStopTicks++;
        LocalPlayer p = mc.player;
        if (p == null) return;
        // o Stand do dono do tempo continua animando mesmo com o mundo congelado
        if (ClientState.timeStopped && ClientState.timeStopOwner != null && mc.level != null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof StandEntity se && ClientState.timeStopOwner.equals(se.ownerUuid())) mc.level.tickNonPassenger(se);
            }
        }
        if (ClientState.selfFrozen && ClientState.timeStopped) {
            if (!ClientState.lockSet) {
                ClientState.lockYaw = p.getYRot();
                ClientState.lockPitch = p.getXRot();
                ClientState.lockSet = true;
            }
            lockCamera(p);
        }
    }

    private static void lockCamera(LocalPlayer p) {
        p.setYRot(ClientState.lockYaw);
        p.setXRot(ClientState.lockPitch);
        p.yRotO = ClientState.lockYaw;
        p.xRotO = ClientState.lockPitch;
        p.yHeadRot = ClientState.lockYaw;
        p.yHeadRotO = ClientState.lockYaw;
    }

    @SubscribeEvent
    public static void onFramePre(RenderFrameEvent.Pre event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && ClientState.selfFrozen && ClientState.timeStopped && ClientState.lockSet) lockCamera(p);
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(ClientState.selfFrozen && ClientState.timeStopped)) return;
        Input in = event.getInput();
        in.up = false;
        in.down = false;
        in.left = false;
        in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
        in.forwardImpulse = 0F;
        in.leftImpulse = 0F;
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (ClientState.selfFrozen && ClientState.timeStopped) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    // ---------- 1) flash de cores invertidas ----------
    @SubscribeEvent
    public static void onGuiPre(RenderGuiEvent.Pre event) {
        if (!ClientState.timeStopped || ClientState.timeStopTicks >= FLASH_TICKS) return;
        var g = event.getGuiGraphics();
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.flush();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ZERO);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        b.addVertex(m, 0, 0, 0).setColor(255, 255, 255, 255);
        b.addVertex(m, 0, h, 0).setColor(255, 255, 255, 255);
        b.addVertex(m, w, h, 0).setColor(255, 255, 255, 255);
        b.addVertex(m, w, 0, 0).setColor(255, 255, 255, 255);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }

    // ---------- 2) preto e branco (exceto dono + Stand) ----------
    private static PostChain chain(Minecraft mc) {
        if (chainFailed) return null;
        try {
            if (chain == null) {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(),
                        ResourceLocation.fromNamespaceAndPath(JojoMod.MOD_ID, "shaders/post/timestop_gray.json"));
                chainW = mc.getWindow().getWidth();
                chainH = mc.getWindow().getHeight();
                // obrigatorio: define a matriz do shader (sem isso o PostPass dispara NullPointerException)
                chain.resize(chainW, chainH);
            }
            int w = mc.getWindow().getWidth();
            int h = mc.getWindow().getHeight();
            if (w != chainW || h != chainH) {
                chain.resize(w, h);
                chainW = w;
                chainH = h;
            }
            return chain;
        } catch (Exception e) {
            chainFailed = true;
            e.printStackTrace();
            return null;
        }
    }

    @SubscribeEvent
    public static void onLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        if (!ClientState.timeStopped || ClientState.timeStopTicks < FLASH_TICKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        PostChain pc = chain(mc);
        if (pc == null) return;

        try {
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            pc.process(0.0F);
        } catch (Exception ex) {
            // nunca derruba o jogo por causa do efeito visual
            chainFailed = true;
            ex.printStackTrace();
        } finally {
            mc.getMainRenderTarget().bindWrite(true);
            RenderSystem.enableDepthTest();
        }
        if (chainFailed) return;

        // devolve as cores ao dono do tempo e ao Stand dele
        Camera cam = event.getCamera();
        Vec3 cp = cam.getPosition();
        PoseStack ps = event.getPoseStack();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        EntityRenderDispatcher disp = mc.getEntityRenderDispatcher();

        for (Entity e : mc.level.entitiesForRendering()) {
            boolean keep = false;
            if (e instanceof Player pl && pl.getUUID().equals(ClientState.timeStopOwner)) {
                keep = !(e == cam.getEntity() && !cam.isDetached());
            } else if (e instanceof StandEntity se && ClientState.timeStopOwner != null
                    && ClientState.timeStopOwner.equals(se.ownerUuid())) {
                keep = true;
            }
            if (!keep) continue;
            double x = Mth.lerp((double) pt, e.xo, e.getX()) - cp.x;
            double y = Mth.lerp((double) pt, e.yo, e.getY()) - cp.y;
            double z = Mth.lerp((double) pt, e.zo, e.getZ()) - cp.z;
            float yaw = Mth.lerp(pt, e.yRotO, e.getYRot());
            colorPass = true;
            try {
                disp.render(e, x, y, z, yaw, pt, ps, buf, disp.getPackedLightCoords(e, pt));
            } finally {
                colorPass = false;
            }
        }
        buf.endBatch();
    }
}
