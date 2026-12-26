package dev.krabs.enemyarmor.core;

import java.util.*;

public final class Tracker {
    private static final long COMBAT_MILLIS = 10_000;
    private static final int MAX_PROFILES = 500;
    private final Map<UUID, PlayerRecord> records = new LinkedHashMap<>();
    private boolean serverSendsDurability;

    public void update(Collection<Observation> seen, long now) {
        for (PlayerRecord r : records.values()) r.live = false;
        // First pass, so that one damaged piece verifies the server for everyone in this scan.
        for (Observation o : seen)
            for (Seen s : o.pieces())
                if (s.itemId() != null && s.damage() > 0) serverSendsDurability = true;
        for (Observation o : seen) {
            PlayerRecord r = records.computeIfAbsent(o.uuid(), id -> new PlayerRecord());
            r.uuid = o.uuid();
            r.name = o.name();
            r.live = true;
            r.distance = o.distance();
            r.lastSeenMillis = now;
            if (o.meleeHit() || o.attacking()) r.combatUntilMillis = now + COMBAT_MILLIS;
            for (int i = 0; i < 4; i++)
                r.pieces[i].update(o.pieces()[i], o.meleeHit(), r.inCombat(now), serverSendsDurability);
        }
        while (records.size() > MAX_PROFILES) {
            records.values().stream().min(Comparator.comparingLong(r -> r.lastSeenMillis))
                    .ifPresent(oldest -> records.remove(oldest.uuid));
        }
    }

    public boolean serverSendsDurability() { return serverSendsDurability; }
    public PlayerRecord get(UUID id) { return records.get(id); }
    public Collection<PlayerRecord> all() { return records.values(); }
    public void remove(UUID id) { records.remove(id); }
    public void clear() { records.clear(); }
    public void markAllOutdated() { records.values().forEach(r -> r.live = false); }
    public void load(Collection<PlayerRecord> saved) { saved.forEach(r -> records.put(r.uuid, r)); }
    public void reset() { records.clear(); serverSendsDurability = false; }

    /** Live players, target first, then those in combat, then nearest. */
    public List<PlayerRecord> ranked(UUID target, long now) {
        List<PlayerRecord> out = new ArrayList<>();
        for (PlayerRecord r : records.values()) if (r.live) out.add(r);
        out.sort(Comparator.<PlayerRecord, Boolean>comparing(r -> !r.uuid.equals(target))
                .thenComparing(r -> !r.inCombat(now))
                .thenComparingDouble(r -> r.distance));
        return out;
    }
}
