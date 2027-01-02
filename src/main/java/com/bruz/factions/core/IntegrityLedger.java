package com.bruz.factions.core;

import java.util.*;

/** A server-thread ledger for one dimension. No block references or chunk access. */
public final class IntegrityLedger {
    public static final long MINUTE = 20 * 60;
    public static final int LIMIT = 1_000_000;
    private final Map<Long, Wound> wounds;
    private final TreeSet<Wound> expiry = new TreeSet<>(
        Comparator.comparingLong(Wound::expires).thenComparingLong(Wound::position));

    public record Wound(long position, int maximum, int damage, long lastHit) {
        long expires() { return lastHit + (10L + damage) * MINUTE; }
        int outstanding(long now) {
            long repaired = Math.max(0, (now - lastHit) / MINUTE - 10);
            return (int)Math.max(0, damage - repaired);
        }
    }

    public IntegrityLedger(Map<Long, Wound> empty) {
        if (!empty.isEmpty()) throw new IllegalArgumentException("Expected empty ledger");
        wounds = empty;
    }

    public int size() { return wounds.size(); }

    public int damage(long pos, long now) {
        Wound w = wounds.get(pos);
        return w == null ? 0 : w.outstanding(now);
    }

    public int remaining(long pos, int maximum, long now) {
        return maximum < 0 ? -1 : Math.max(0, maximum - damage(pos, now));
    }

    /** Only positive hits restart the clock. A breach leaves a scar even after rebuilding.
     * Replacing with cheap material must never truncate pre-existing damage. */
    public boolean hit(long pos, int maximum, int amount, long now) {
        if (amount <= 0 || maximum < 0) return false;
        if (maximum == 0 || maximum > LIMIT || amount > LIMIT)
            throw new IllegalArgumentException("Invalid SI values");
        int before = damage(pos, now);
        int after = Math.max(before, Math.min(maximum, before + amount));
        Wound next = new Wound(pos, maximum, after, now);
        Wound previous = wounds.put(pos, next);
        if (previous != null) expiry.remove(previous);
        expiry.add(next);
        return after >= maximum;
    }

    /** Bounded even after extended unload. Reads heal lazily irrespective of backlog. */
    public int prune(long now, int budget) {
        int count = 0;
        while (count < budget && !expiry.isEmpty() && expiry.first().expires() <= now) {
            wounds.remove(expiry.pollFirst().position);
            count++;
        }
        return count;
    }

    // Three longs per damaged position. Absolute game ticks survive save/reload.
    public long[] snapshot() {
        long[] data = new long[Math.multiplyExact(size(), 3)];
        int i = 0;
        for (Wound w : expiry) {
            data[i++] = w.position;
            data[i++] = ((long)w.maximum << 32) | (w.damage & 0xffffffffL);
            data[i++] = w.lastHit;
        }
        return data;
    }

    public void restore(long[] data) {
        if (data.length % 3 != 0 || size() != 0) throw new IllegalArgumentException("Invalid SI ledger");
        for (int i = 0; i < data.length; i += 3) {
            int maximum = (int)(data[i+1] >>> 32), damage = (int)data[i+1];
            Wound w = new Wound(data[i], maximum, damage, data[i+2]);
            if (maximum < 1 || maximum > LIMIT || damage < 1 || damage > LIMIT ||
                w.lastHit < 0 || w.expires() < w.lastHit || wounds.putIfAbsent(w.position, w) != null)
                throw new IllegalArgumentException("Corrupt SI record");
            expiry.add(w);
        }
    }
}
