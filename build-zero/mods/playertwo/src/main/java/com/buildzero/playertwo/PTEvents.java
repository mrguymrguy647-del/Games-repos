package com.buildzero.playertwo;

import com.buildzero.playertwo.util.Scheduler;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;

@Mod.EventBusSubscriber(modid = PlayerTwoMod.MODID)
public final class PTEvents {

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (event.player instanceof ServerPlayer player && player.tickCount % 20 == 7) {
            try {
                Stalker.tickSecond(player);
            } catch (RuntimeException e) {
                SelfTest.report("stalker", e);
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
            Stalker.forget(player);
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
        Stalker.clear();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    /** /playertwo summon [watch|stalk|behind] - operators only. */
    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("playertwo")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("summon")
                        .executes(ctx -> summon(ctx.getSource(), ctx.getSource().getPlayerOrException(), "behind"))
                        .then(Commands.argument("mode", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        new String[]{"watch", "stalk", "behind"}, builder))
                                .executes(ctx -> summon(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "mode"))))));
    }

    private static int summon(CommandSourceStack source, ServerPlayer player, String modeName) {
        PlayerTwoEntity.Mode mode;
        try {
            mode = PlayerTwoEntity.Mode.valueOf(modeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Unknown mode: " + modeName));
            return 0;
        }
        PlayerTwoEntity two = PlayerTwoEntity.spawnFor(player, mode, true);
        if (two == null) {
            source.sendFailure(Component.literal("No room for it here."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("..."), false);
        return 1;
    }

    private PTEvents() {
    }
}
