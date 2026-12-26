package dev.krabs.enemyarmor.core;

/** What the client can see in one armor slot right now. itemId is null for an empty or untracked slot. */
public record Seen(String itemId, int damage, int maxDamage, boolean mending, int unbreaking) {
    public static final Seen EMPTY = new Seen(null, 0, 0, false, 0);
}
