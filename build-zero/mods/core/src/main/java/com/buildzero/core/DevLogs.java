package com.buildzero.core;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The Creator's dev logs, as tattered written books. Chapter 1: logs 1 to 5.
 * Found logs are remembered per player, so the next leftovers carry the next page.
 */
public final class DevLogs {
    public static final String TAG_LOG = "buildzero_log";
    private static final String TAG_FOUND = "buildzero_logs_found";
    private static final String CREATOR = "██████";

    private static final String[][] LOGS = {
            {
                    "May 10, 2009\n\nBuild 0 runs.\nGrass, dirt, stone.\nNo animals yet, no monsters. Just me and the cave.\n\nIt's ugly.\nIt's mine.\n\n- " + CREATOR
            },
            {
                    "May 13\n\nAdded pigs and sheep to test the new AI. Twenty of them.\n\nWent to make coffee. Came back: zero.\n\nRaw meat in the grass. XP on the ground.",
                    "There is no code that kills them.\n\nI checked. Twice.\n\n- " + CREATOR
            },
            {
                    "May 17\n\nThe world keeps building rooms.\n4x4. Wooden floor. One door, always facing my spawn.\n\nI never wrote a room generator.",
                    "I searched the whole project for the word 'room'.\n\nNothing.\n\nThere are 11 rooms now."
            },
            {
                    "May 21\n\nThere is a second player in Build 0.\n\nIt is singleplayer. There is no network code. There is no player 2.",
                    "It has my skin.\nI never gave it a face, so the game covers it with a black bar.\n\nIt does what I do. I crouch, it crouches. I jump, it jumps.",
                    "It only moves when I'm not looking."
            },
            {
                    "May 24\n\nIt joined the game again. With my name.\n\nI looked at it for too long and the bar came off.",
                    "That is not my face.\n\nThat is not anyone's face.",
                    "I'm deleting Build 0 tonight. Every copy, every backup.\n\nIf you are reading this, I missed one.\n\nDon't look at it for too long.\n\n- " + CREATOR
            }
    };

    public static int count() {
        return LOGS.length;
    }

    public static ItemStack book(int number) {
        int index = Math.max(1, Math.min(LOGS.length, number)) - 1;
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", String.format("dev_log_%02d.txt", index + 1));
        tag.putString("author", CREATOR);
        tag.putInt("generation", 3);
        tag.putBoolean("resolved", true);
        ListTag pages = new ListTag();
        for (String page : LOGS[index]) {
            pages.add(StringTag.valueOf(Component.Serializer.toJson(page(page))));
        }
        tag.put("pages", pages);
        tag.putInt(TAG_LOG, index + 1);
        return book;
    }

    /** Faded grey ink, with the Creator's name printed as a solid black bar. */
    private static Component page(String text) {
        MutableComponent out = Component.empty();
        List<String> parts = new ArrayList<>();
        int start = 0;
        int at;
        while ((at = text.indexOf(CREATOR, start)) >= 0) {
            parts.add(text.substring(start, at));
            parts.add(CREATOR);
            start = at + CREATOR.length();
        }
        parts.add(text.substring(start));
        for (String part : parts) {
            if (part.equals(CREATOR)) {
                out.append(Component.literal(CREATOR).withStyle(ChatFormatting.BLACK));
            } else {
                out.append(Component.literal(part).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        return out;
    }

    public static boolean found(ServerPlayer player, int number) {
        return (player.getPersistentData().getInt(TAG_FOUND) & (1 << number)) != 0;
    }

    public static void markFound(ServerPlayer player, int number) {
        CompoundTag data = player.getPersistentData();
        data.putInt(TAG_FOUND, data.getInt(TAG_FOUND) | (1 << number));
    }

    /** The lowest-numbered log this player has not picked up yet, or -1. */
    public static int nextUnfound(ServerPlayer player) {
        for (int i = 1; i <= LOGS.length; i++) {
            if (!found(player, i)) {
                return i;
            }
        }
        return -1;
    }

    public static void copyProgress(ServerPlayer from, ServerPlayer to) {
        to.getPersistentData().putInt(TAG_FOUND, from.getPersistentData().getInt(TAG_FOUND));
    }

    private DevLogs() {
    }
}
