package com.jojomod.client;

import com.jojomod.AbilityList;
import com.jojomod.JojoMod;
import com.jojomod.network.ActionPayload;
import com.jojomod.network.ClientState;
import com.jojomod.network.SyncPayload;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = JojoMod.MOD_ID, value = Dist.CLIENT)
public class ClientGameBus {
    private static final ResourceLocation BLOOD_TEX =
            ResourceLocation.fromNamespaceAndPath(JojoMod.MOD_ID, "textures/gui/blood.png");

    private static boolean blockSent = false;

    private static boolean mcShift() {
        Minecraft m = Minecraft.getInstance();
        return m.player != null && m.player.isShiftKeyDown();
    }

    /** No modo de combate com Stand, o botao direito serve para bloquear (nao usa item/bloco). */
    @SubscribeEvent
    public static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && ClientState.sync.combat() && ClientState.sync.standActive()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            PacketDistributor.sendToServer(new ActionPayload(8, mcShift() ? "s" : "")); // modo piloto: marcar alvo
        }
    }

    // ---------- modo de combate: teclas 1-9 usam as habilidades da hotbar ----------
    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !ClientState.sync.combat()) return;
        KeyMapping[] keys = mc.options.keyHotbarSlots;
        List<String> hotbar = ClientState.sync.hotbar();
        for (int i = 0; i < 9; i++) {
            while (keys[i].consumeClick()) {
                String id = i < hotbar.size() ? hotbar.get(i) : "";
                if (!id.isEmpty()) PacketDistributor.sendToServer(new ActionPayload(1, id));
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        // bloqueio com o Stand: segurar o botao direito no modo de combate
        boolean wantBlock = mc.screen == null && ClientState.sync.combat() && ClientState.sync.standActive()
                && mc.options.keyUse.isDown();
        if (wantBlock != blockSent) {
            blockSent = wantBlock;
            PacketDistributor.sendToServer(new ActionPayload(7, wantBlock ? "1" : "0"));
        }

        while (ClientModBus.TOGGLE_STAND.consumeClick()) {
            PacketDistributor.sendToServer(new ActionPayload(0, ""));
        }
        while (ClientModBus.VAMPIRE.consumeClick()) {
            PacketDistributor.sendToServer(new ActionPayload(2, ""));
        }
        while (ClientModBus.COMBAT.consumeClick()) {
            PacketDistributor.sendToServer(new ActionPayload(5, ""));
        }
        while (ClientModBus.STATUS.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(ClientState.sync.combat() ? new AbilityLoadoutScreen() : new JojoStatusScreen());
            }
        }
    }

    /** No modo de combate o scroll nao troca o slot da hotbar normal. */
    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && ClientState.sync.combat()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.reset();
    }

    // ---------- HUD ----------
    @SubscribeEvent
    public static void onLayerPre(RenderGuiLayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        SyncPayload s = ClientState.sync;
        GuiGraphics g = event.getGuiGraphics();

        // barra de sangue no lugar da fome
        if (VanillaGuiLayers.FOOD_LEVEL.equals(event.getName())) {
            if (!s.vampire() || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
            event.setCanceled(true);
            int x0 = g.guiWidth() / 2 + 91 - 9;
            int y = g.guiHeight() - 39;
            for (int i = 0; i < 10; i++) {
                int val = s.blood() - i * 2;
                int u = val >= 2 ? 18 : val == 1 ? 9 : 0;
                g.blit(BLOOD_TEX, x0 - i * 8, y, (float) u, 0.0F, 9, 9, 27, 9);
            }
            return;
        }

        // hotbar de habilidades no lugar da hotbar normal
        if (VanillaGuiLayers.HOTBAR.equals(event.getName()) && s.combat()) {
            event.setCanceled(true);
            renderAbilityHotbar(g, mc.font, s);
            renderBreathBar(g);
        }
    }

    @SubscribeEvent
    public static void onLayerPost(RenderGuiLayerEvent.Post event) {
        if (!VanillaGuiLayers.HOTBAR.equals(event.getName())) return;
        // No modo de combate a hotbar normal e cancelada (e este evento nao dispara); a barra sai no Pre.
        if (ClientState.sync.combat()) return;
        renderBreathBar(event.getGuiGraphics());
    }

    /** Barra de "respiracao" do tempo parado (Star Platinum / The World). */
    static void renderBreathBar(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        SyncPayload s = ClientState.sync;
        if (mc.player == null || !s.standActive()) return;
        if (!(s.stand().equals("star_platinum") || s.stand().equals("the_world"))) return;
        int w = 182;
        int x = g.guiWidth() / 2 - 91;
        int y = g.guiHeight() - 58;
        int filled = s.maxBreath() <= 0 ? 0 : w * Math.min(s.breath(), s.maxBreath()) / s.maxBreath();
        g.fill(x - 1, y - 1, x + w + 1, y + 6, 0xFF000000);
        g.fill(x, y, x + w, y + 5, 0xFF1A2230);
        g.fill(x, y, x + filled, y + 5, 0xFF38B6FF);
        g.drawString(mc.font, Component.translatable("gui.jojomod.breath", s.breath(), s.maxBreath()), x, y - 10, 0x9FD8FF, true);
    }

    static void renderAbilityHotbar(GuiGraphics g, Font font, SyncPayload s) {
        int x0 = g.guiWidth() / 2 - 91;
        int y = g.guiHeight() - 22;
        List<AbilityList.Entry> all = AbilityList.all(s);
        g.fill(x0 - 2, y - 2, x0 + 182 + 2, y + 22, 0xAA000000);
        for (int i = 0; i < 9; i++) {
            int x = x0 + i * 20;
            String id = i < s.hotbar().size() ? s.hotbar().get(i) : "";
            AbilityList.Entry e = id.isEmpty() ? null : AbilityList.find(all, id);
            int border = e == null ? 0xFF3A3A3A : switch (e.kind()) {
                case "combat" -> 0xFF8E44AD;
                case "qol" -> 0xFF27AE60;
                case "hamon" -> 0xFFF1C40F;
                default -> 0xFFC0392B;
            };
            g.fill(x, y, x + 20, y + 22, border);
            g.fill(x + 1, y + 1, x + 19, y + 21, 0xFF15151F);
            g.drawString(font, String.valueOf(i + 1), x + 3, y + 3, 0xFFFFFF, false);
            if (e != null) {
                String name = I18n.get("ability.jojomod." + id);
                g.pose().pushPose();
                g.pose().translate(x + 2, y + 13, 0);
                g.pose().scale(0.5F, 0.5F, 1F);
                g.drawString(font, font.plainSubstrByWidth(name, 34), 0, 0, e.unlocked() ? 0xDDDDDD : 0x777777, false);
                g.pose().popPose();
            }
        }
    }
}
