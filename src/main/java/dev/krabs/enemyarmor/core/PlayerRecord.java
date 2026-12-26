package dev.krabs.enemyarmor.core;

import java.util.UUID;

/** One profile per UUID. Slot order: helmet, chestplate, leggings, boots. */
public final class PlayerRecord {
    public static final String[] SLOT_NAMES = {"Helmet", "Chestplate", "Leggings", "Boots"};

    public UUID uuid;
    public String name;
    public long lastSeenMillis;
    public PieceState[] pieces = {new PieceState(), new PieceState(), new PieceState(), new PieceState()};
    /** False means everything here is OUTDATED. Never saved, so loaded profiles start outdated. */
    public transient boolean live;
    public transient long combatUntilMillis;
    public transient double distance;

    public boolean inCombat(long now) { return now < combatUntilMillis; }
}
