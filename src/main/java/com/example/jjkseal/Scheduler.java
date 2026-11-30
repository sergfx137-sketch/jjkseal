package com.example.jjkseal;

import java.util.ArrayList;
import java.util.List;

/** Отложенные действия на серверном потоке. */
public final class Scheduler {
    private static final class Task {
        int ticks;
        final Runnable action;
        Task(int ticks, Runnable action) { this.ticks = ticks; this.action = action; }
    }

    private static final List<Task> TASKS = new ArrayList<>();

    public static void later(int ticks, Runnable action) { TASKS.add(new Task(ticks, action)); }

    public static void tick() {
        List<Task> ready = new ArrayList<>();
        TASKS.removeIf(t -> {
            if (--t.ticks > 0) return false;
            ready.add(t);
            return true;
        });
        ready.forEach(t -> t.action.run());
    }

    public static void clear() { TASKS.clear(); }
}
