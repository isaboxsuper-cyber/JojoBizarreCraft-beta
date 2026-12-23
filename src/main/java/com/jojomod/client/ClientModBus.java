package com.jojomod.client;

import com.jojomod.JojoMod;
import com.jojomod.ModEntities;
import com.jojomod.ModItems;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = JojoMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModBus {
    public static final String CATEGORY = "key.categories.jojomod";

    public static final KeyMapping TOGGLE_STAND = new KeyMapping("key.jojomod.toggle_stand",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
    /** ALT: entra/sai do modo de combate (hotbar de habilidades nas teclas 1-9). */
    public static final KeyMapping COMBAT = new KeyMapping("key.jojomod.combat",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);
    public static final KeyMapping VAMPIRE = new KeyMapping("key.jojomod.vampire",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    /** J: status; em modo de combate abre a tela para arrastar habilidades para a hotbar. */
    public static final KeyMapping STATUS = new KeyMapping("key.jojomod.status",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_STAND);
        event.register(COMBAT);
        event.register(VAMPIRE);
        event.register(STATUS);
    }

    @SubscribeEvent
    public static void registerHatColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> 0xFF000000 | com.jojomod.item.HatItem.color(stack, tint), ModItems.ZEPPELI_HAT.get());
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ZeppeliRenderer.LAYER, ZeppeliRenderer::createLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ZEPPELI.get(), ZeppeliRenderer::new);
        event.registerEntityRenderer(ModEntities.STAND.get(), StandRenderer::new);
        event.registerEntityRenderer(ModEntities.DIO_KNIFE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
    }
}
