package com.vinyasvastha.opdrecord;

public final class AccessRules {

    public static final long TRIAL_MS = 45L * 24 * 60 * 60 * 1000;
    public static final long PROVISIONAL_GRACE_MS = 7L * 24 * 60 * 60 * 1000;

    private final long trialMs;

    public AccessRules(long trialMs) { this.trialMs = trialMs; }

    public AccessRules() { this(TRIAL_MS); }

    public Licence.State state(boolean owned, boolean confirmed,
                               long firstSeenMs, long lastConfirmedMs, long nowMs) {
        return state(owned, confirmed, false, firstSeenMs, lastConfirmedMs, nowMs);
    }

    public Licence.State state(boolean owned, boolean confirmed, boolean expired,
                               long firstSeenMs, long lastConfirmedMs, long nowMs) {
        if (owned) return Licence.State.FULL_PURCHASED;
        if (expired) return Licence.State.READ_ONLY;

        long effectiveNow = Math.max(nowMs, lastConfirmedMs);

        if (effectiveNow - firstSeenMs < trialMs) {
            return confirmed
                    ? Licence.State.FULL_TRIAL
                    : (effectiveNow - firstSeenMs < PROVISIONAL_GRACE_MS
                            ? Licence.State.FULL_TRIAL
                            : Licence.State.READ_ONLY);
        }
        return Licence.State.READ_ONLY;
    }

    public Integer daysLeft(boolean owned, long firstSeenMs,
                            long lastConfirmedMs, long nowMs) {
        return daysLeft(owned, false, firstSeenMs, lastConfirmedMs, nowMs);
    }

    public Integer daysLeft(boolean owned, boolean expired, long firstSeenMs,
                            long lastConfirmedMs, long nowMs) {
        if (owned) return null;
        if (expired) return 0;
        long effectiveNow = Math.max(nowMs, lastConfirmedMs);
        long left = trialMs - (effectiveNow - firstSeenMs);
        if (left <= 0) return 0;
        return (int) ((left + 86_399_999L) / 86_400_000L);
    }

    public boolean readOnly(boolean owned, boolean confirmed, long firstSeenMs,
                            long lastConfirmedMs, long nowMs) {
        return state(owned, confirmed, firstSeenMs, lastConfirmedMs, nowMs)
                == Licence.State.READ_ONLY;
    }

    public long advanceConfirmed(long storedMs, long nowMs) {
        return Math.max(storedMs, nowMs);
    }

    public long reconcileFirstSeen(long provisionalMs, long confirmedMs) {
        if (provisionalMs <= 0L) return confirmedMs;
        if (confirmedMs <= 0L) return provisionalMs;
        return Math.min(provisionalMs, confirmedMs);
    }
}
