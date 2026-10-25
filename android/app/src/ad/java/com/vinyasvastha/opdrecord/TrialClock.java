package com.vinyasvastha.opdrecord;

public interface TrialClock {

    long now();

    final class Fixed implements TrialClock {
        private final long t;
        public Fixed(long t) { this.t = t; }
        @Override public long now() { return t; }
    }

    final class SystemClock implements TrialClock {
        @Override public long now() { return System.currentTimeMillis(); }
    }
}
