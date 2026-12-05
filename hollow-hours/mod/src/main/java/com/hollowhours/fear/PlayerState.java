package com.hollowhours.fear;

import javax.annotation.Nullable;
import java.util.UUID;

/** Per-player horror state. Fear itself is also stored on the player so it survives relogging. */
public final class PlayerState {
    /** 0 = calm, 100 = terrified. */
    public float fear;

    /** Snapshot of the player's surroundings, refreshed once per second. */
    public int light = 15;
    public boolean night;
    public boolean outdoors = true;
    public boolean underground;
    public boolean alone = true;

    public long nextEventTick;
    public long nextHollowTick;
    @Nullable
    public UUID activeHollow;

    public int heartbeatCooldown;

    public boolean sleepRolled;
    public boolean bedScareArmed;
    public int bedScareAtTick;
    public long lastBedScareDay = -1L;

    /** Spreads the once-per-second work of different players over different ticks. */
    public final int phase;

    public PlayerState(int phase) {
        this.phase = phase;
    }
}
