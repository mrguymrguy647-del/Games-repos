package com.buildzero.playertwo.util;

import com.buildzero.playertwo.SelfTest;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Tiny server-thread task scheduler driven by the server tick. Used to spread a scare
 * over time (footsteps getting closer, knocks, a door closing again...).
 */
public final class Scheduler {
    private static final List<Task> TASKS = new ArrayList<>();
    private static long now;

    private record Task(long runAt, Runnable action) {
    }

    /** Must be called from the server thread. */
    public static void schedule(int delayTicks, Runnable action) {
        TASKS.add(new Task(now + Math.max(1, delayTicks), action));
    }

    public static void tick() {
        now++;
        if (TASKS.isEmpty()) {
            return;
        }
        List<Runnable> due = new ArrayList<>();
        Iterator<Task> it = TASKS.iterator();
        while (it.hasNext()) {
            Task task = it.next();
            if (task.runAt() <= now) {
                due.add(task.action());
                it.remove();
            }
        }
        for (Runnable action : due) {
            try {
                action.run();
            } catch (RuntimeException e) {
                SelfTest.report("scheduled task", e);
            }
        }
    }

    public static void clear() {
        TASKS.clear();
    }

    private Scheduler() {
    }
}
