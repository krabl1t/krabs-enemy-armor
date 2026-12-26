package dev.krabs.enemyarmor.core;

/** Independent tracking data for one armor slot of one player. */
public final class PieceState {
    public enum Change { NONE, DAMAGE, MENDING_LIKELY, REPAIR_UNKNOWN_CAUSE, NEW_ITEM, BROKE }

    public String itemId;
    public int remaining;
    public int maxDurability;
    public Accuracy accuracy = Accuracy.UNKNOWN;
    public boolean broken;
    public int combatLoss;
    public int hitsWhileUnverified;
    public transient Change lastChange = Change.NONE;
    private transient int lastDamage = -1;

    public boolean present() { return itemId != null; }

    /** Never rounds a damaged piece up to 100% or a usable piece down to 0%. */
    public int percent() {
        if (maxDurability <= 0 || remaining <= 0) return 0;
        if (remaining >= maxDurability) return 100;
        return (int) Math.max(1, Math.min(99, Math.round(100.0 * remaining / maxDurability)));
    }

    /**
     * @param serverSendsDurability true once any other player's armor has been seen with damage on this
     *        connection. Until then a "full" reading may be real or may be hidden by the server.
     */
    void update(Seen s, boolean meleeHit, boolean inCombat, boolean serverSendsDurability) {
        lastChange = Change.NONE;
        if (s.itemId() == null) {
            // An armor piece that vanishes during a fight while nearly destroyed has most likely broken.
            if (present() && !broken && inCombat && accuracy != Accuracy.UNKNOWN && remaining <= 10) {
                broken = true;
                remaining = 0;
                accuracy = Accuracy.ESTIMATED;
                lastChange = Change.BROKE;
            } else if (!broken) {
                clear();
            }
            return;
        }
        boolean sameItem = !broken && s.itemId().equals(itemId) && s.maxDamage() == maxDurability;
        if (!sameItem) {
            clear();
            itemId = s.itemId();
            maxDurability = s.maxDamage();
            lastChange = Change.NEW_ITEM;
        } else if (lastDamage >= 0 && s.damage() > lastDamage) {
            lastChange = Change.DAMAGE;
            if (inCombat) combatLoss += s.damage() - lastDamage;
        } else if (lastDamage >= 0 && s.damage() < lastDamage) {
            lastChange = s.mending() ? Change.MENDING_LIKELY : Change.REPAIR_UNKNOWN_CAUSE;
        }
        lastDamage = s.damage();

        if (s.damage() > 0 || serverSendsDurability) {
            remaining = Math.max(0, s.maxDamage() - s.damage());
            accuracy = Accuracy.EXACT;
            hitsWhileUnverified = 0;
            return;
        }
        if (meleeHit) hitsWhileUnverified++;
        if (hitsWhileUnverified >= 4) {
            // Hits landed but the reading stayed "full": the value is probably hidden. Rough guess only.
            double chance = 0.6 + 0.4 / (s.unbreaking() + 1);
            remaining = Math.max(1, s.maxDamage() - (int) Math.round(hitsWhileUnverified * chance));
            accuracy = Accuracy.ESTIMATED;
        } else {
            remaining = 0;
            accuracy = Accuracy.UNKNOWN;
        }
    }

    private void clear() {
        itemId = null;
        remaining = 0;
        maxDurability = 0;
        accuracy = Accuracy.UNKNOWN;
        broken = false;
        combatLoss = 0;
        hitsWhileUnverified = 0;
        lastDamage = -1;
    }
}
