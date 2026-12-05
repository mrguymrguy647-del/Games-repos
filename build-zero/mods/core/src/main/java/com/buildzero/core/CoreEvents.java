package com.buildzero.core;

import com.buildzero.core.util.Scheduler;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

@Mod.EventBusSubscriber(modid = BuildZeroCore.MODID)
public final class CoreEvents {
    /** Mods whose creatures are part of Build Zero and may still appear. */
    private static final Set<String> ALLOWED_NAMESPACES = Set.of("playertwo", "buildzero", "buildzero_oldworld");

    /** The world is empty: nothing spawns on its own. Spawn eggs and commands still work. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (!CoreConfig.noMobs() || !blockedType(event.getSpawnType())) {
            return;
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
        if (key != null && ALLOWED_NAMESPACES.contains(key.getNamespace())) {
            return;
        }
        event.setSpawnCancelled(true);
    }

    static boolean blockedType(MobSpawnType type) {
        return switch (type) {
            case NATURAL, CHUNK_GENERATION, STRUCTURE, PATROL, REINFORCEMENT, JOCKEY, EVENT, SPAWNER -> true;
            default -> false;
        };
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (event.player instanceof ServerPlayer player && player.tickCount % 20 == 13) {
            try {
                Leftovers.tickSecond(player);
            } catch (RuntimeException e) {
                SelfTest.report("leftovers", e);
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
    public static void onPickup(PlayerEvent.ItemPickupEvent event) {
        ItemStack stack = event.getStack();
        if (event.getEntity() instanceof ServerPlayer player && stack.hasTag() && stack.getTag().contains(DevLogs.TAG_LOG)) {
            DevLogs.markFound(player, stack.getTag().getInt(DevLogs.TAG_LOG));
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer from && event.getEntity() instanceof ServerPlayer to) {
            DevLogs.copyProgress(from, to);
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
            Leftovers.forget(player);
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
        Leftovers.clear();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    /** /buildzero log <1-5>, /buildzero leftovers - operators only. */
    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("buildzero")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("log")
                        .then(Commands.argument("number", IntegerArgumentType.integer(1, DevLogs.count()))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    int n = IntegerArgumentType.getInteger(ctx, "number");
                                    player.getInventory().add(DevLogs.book(n));
                                    ctx.getSource().sendSuccess(() -> Component.literal("dev_log_0" + n + ".txt recovered"), false);
                                    return 1;
                                })))
                .then(Commands.literal("leftovers")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (!Leftovers.spawn(player, true)) {
                                ctx.getSource().sendFailure(Component.literal("Nowhere to put it."));
                                return 0;
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal("Something got there first."), false);
                            return 1;
                        })));
    }

    private CoreEvents() {
    }
}
