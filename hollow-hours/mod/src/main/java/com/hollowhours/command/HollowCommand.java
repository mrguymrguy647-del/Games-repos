package com.hollowhours.command;

import com.hollowhours.director.Director;
import com.hollowhours.entity.HollowEntity;
import com.hollowhours.fear.FearManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/**
 * /hollow summon [watch|creep|chase|flash]
 * /hollow fear [value]
 * /hollow event <name>
 * Operators only (cheats on in singleplayer).
 */
public final class HollowCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hollow")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("summon")
                        .executes(ctx -> summon(ctx.getSource(), ctx.getSource().getPlayerOrException(), "watch"))
                        .then(Commands.argument("mode", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        new String[]{"watch", "creep", "chase", "flash"}, builder))
                                .executes(ctx -> summon(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "mode")))))
                .then(Commands.literal("fear")
                        .executes(ctx -> showFear(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("value", FloatArgumentType.floatArg(0.0F, 100.0F))
                                .executes(ctx -> setFear(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                        FloatArgumentType.getFloat(ctx, "value")))))
                .then(Commands.literal("event")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Director.scareIds(), builder))
                                .executes(ctx -> event(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "name"))))));
    }

    private static int summon(CommandSourceStack source, ServerPlayer player, String modeName) {
        HollowEntity.Mode mode;
        try {
            mode = HollowEntity.Mode.valueOf(modeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Unknown mode: " + modeName));
            return 0;
        }
        HollowEntity hollow = HollowEntity.spawnFor(player, mode, true);
        if (hollow == null) {
            source.sendFailure(Component.literal("No room for it here. Try somewhere more open."));
            return 0;
        }
        FearManager.get(player).activeHollow = hollow.getUUID();
        source.sendSuccess(() -> Component.literal("It is here. (" + mode.name().toLowerCase(Locale.ROOT) + ")"), false);
        return 1;
    }

    private static int showFear(CommandSourceStack source, ServerPlayer player) {
        float fear = FearManager.get(player).fear;
        float dread = FearManager.dread(player);
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Fear: %.0f / 100   Dread: %.0f%%",
                fear, dread * 100.0F)), false);
        return 1;
    }

    private static int setFear(CommandSourceStack source, ServerPlayer player, float value) {
        FearManager.setFear(player, value);
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Fear set to %.0f", value)), false);
        return 1;
    }

    private static int event(CommandSourceStack source, ServerPlayer player, String name) {
        Director.Scare scare;
        try {
            scare = Director.Scare.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Unknown event: " + name));
            return 0;
        }
        boolean ok = Director.run(scare, player, FearManager.get(player), true);
        if (!ok) {
            source.sendFailure(Component.literal("Nothing to do that with here (no door, chest, torch or room nearby)."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("..."), false);
        return 1;
    }

    private HollowCommand() {
    }
}
