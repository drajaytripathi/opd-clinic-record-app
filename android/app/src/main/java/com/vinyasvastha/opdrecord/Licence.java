package com.vinyasvastha.opdrecord;

/**
 * Single place the rest of the app queries: "May this user add or edit records?".
 * - Testing (basic) build: Always FULL_PURCHASED / unlocked forever via AlwaysUnlockedLicence.
 * - Production (ad) build: 45-day trial, then read-only paywall until unlocked.
 */
public interface Licence {

    enum State {
        FULL_PURCHASED,
        FULL_TRIAL,
        READ_ONLY
    }

    State state();

    Integer daysLeft();

    default int daysElapsed() { return -1; }

    default String activationId() { return null; }

    default boolean canEdit() { return state() != State.READ_ONLY; }

    void openUnlock();

    String statusLine();

    default void onResume() { }

    default void onDestroy() { }
}
