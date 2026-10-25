package com.vinyasvastha.opdrecord;

public final class AlwaysUnlockedLicence implements Licence {

    @Override public State state() { return State.FULL_PURCHASED; }

    @Override public Integer daysLeft() { return null; }

    @Override public boolean canEdit() { return true; }

    @Override public void openUnlock() { }

    @Override public String statusLine() { return null; }

    @Override public void onResume() { }

    @Override public void onDestroy() { }
}
