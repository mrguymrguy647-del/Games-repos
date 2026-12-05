package com.hollowhours;

import com.hollowhours.command.HollowCommand;
import com.hollowhours.fear.FearManager;
import com.hollowhours.util.Scheduler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

/** Game-bus events. Everything here runs on the logical server, so it works in multiplayer too. */
@Mod.EventBusSubscriber(modid = HollowHours.MODID)
public final class ServerEvents {

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (event.player instanceof ServerPlayer player) {
            try {
                FearManager.tickPlayer(player);
            } catch (RuntimeException e) {
                SelfTest.report("player tick", e);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Scheduler.tick();
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (SelfTest.ENABLED && event.getEntity() instanceof ServerPlayer player) {
            SelfTest.startForPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FearManager.forget(player);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (SelfTest.ENABLED && event.getServer().isDedicatedServer()) {
            SelfTest.startOnDedicatedServer(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        Scheduler.clear();
        FearManager.clear();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        HollowCommand.register(event.getDispatcher());
    }

    private ServerEvents() {
    }
}
