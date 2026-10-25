package com.vinyasvastha.opdrecord;

import android.app.Activity;

/**
 * Selects the licence implementation for the edition being built:
 * - basic (Testing edition): gets AlwaysUnlockedLicence (Class.forName fails -> falls back to AlwaysUnlockedLicence).
 * - ad (User edition): gets TrialLicence with 45-day trial, Firebase server clock, and Play Billing.
 */
public final class LicenceFactory {

    private static final String TRIAL_CLASS = "com.vinyasvastha.opdrecord.TrialLicence";

    private LicenceFactory() { }

    public static Licence create(Activity host) {
        try {
            Class<?> c = Class.forName(TRIAL_CLASS);
            return (Licence) c
                    .getConstructor(Activity.class)
                    .newInstance(host);
        } catch (Throwable notMonetised) {
            return new AlwaysUnlockedLicence();
        }
    }
}
