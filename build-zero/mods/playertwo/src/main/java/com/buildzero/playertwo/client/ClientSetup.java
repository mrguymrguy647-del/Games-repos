package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PTRegistry;
import com.buildzero.playertwo.PlayerTwoMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only registration. Never loaded on a dedicated server. */
@Mod.EventBusSubscriber(modid = PlayerTwoMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PTRegistry.PLAYER_TWO.get(), PlayerTwoRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("jumpscare", JumpscareClient::renderOverlay);
    }

    private ClientSetup() {
    }
}
