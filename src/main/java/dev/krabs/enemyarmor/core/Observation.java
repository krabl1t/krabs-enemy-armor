package dev.krabs.enemyarmor.core;

import java.util.UUID;

/** One nearby player in one scan. pieces has four entries, helmet to boots. */
public record Observation(UUID uuid, String name, double distance, boolean meleeHit, boolean attacking, Seen[] pieces) { }
