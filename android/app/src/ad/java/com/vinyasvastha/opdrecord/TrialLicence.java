package com.vinyasvastha.opdrecord;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.Nullable;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;

public final class TrialLicence implements Licence, Billing.Owner {

    private static final String TAG = "TrialLicence";
    private static final long DAY_MS = 24L * 60 * 60 * 1000;
    private static final long RECHECK_MS = DAY_MS;

    private final Activity host;
    private final TrialStore store;
    private final AccessRules rules = new AccessRules();
    private final TrialClock clock;
    private final Handler main = new Handler(Looper.getMainLooper());

    private Billing billing;
    private UnlockScreen screen;
    private long lastRecheck;

    public TrialLicence(Activity host) {
        this(host, new TrialClock.SystemClock());
    }

    TrialLicence(Activity host, TrialClock clock) {
        this.host = host;
        this.clock = clock;
        this.store = new TrialStore(host.getApplicationContext());
        if (!store.confirmed() && store.firstSeen() == 0L) {
            store.recordProvisionalFirstSeen(clock.now());
        }
        billing = new Billing(host, store, this);
        billing.start();
        screen = new UnlockScreen(host, billing);
        recheck();
    }

    @Override public Licence.State state() {
        Licence.State s = rules.state(store.owned(), store.confirmed(), store.expired(),
                store.firstSeen(), store.lastConfirmed(), clock.now());
        if (s == Licence.State.READ_ONLY && !store.expired()) {
            store.markExpired();
        }
        return s;
    }

    @Override public Integer daysLeft() {
        return rules.daysLeft(store.owned(), store.expired(), store.firstSeen(),
                store.lastConfirmed(), clock.now());
    }

    @Override public int daysElapsed() {
        if (state() == Licence.State.FULL_PURCHASED) return -1;
        long effectiveNow = Math.max(clock.now(), store.lastConfirmed());
        long elapsed = effectiveNow - store.firstSeen();
        if (elapsed < 0) elapsed = 0;
        long days = elapsed / DAY_MS;
        long maxDays = AccessRules.TRIAL_MS / DAY_MS;
        return (int) Math.min(days, maxDays);
    }

    @Override public String activationId() {
        String id = store.orderId();
        return (id == null || id.isEmpty()) ? null : id;
    }

    @Override public void openUnlock() {
        main.post(() -> {
            try {
                screen.show(state(), daysLeft(), billing.pending());
            } catch (Exception e) {
                Log.w(TAG, "cannot open unlock screen", e);
            }
        });
    }

    @Override public void onResume() {
        if (billing != null) billing.onResume();
        long now = clock.now();
        if (now - lastRecheck >= RECHECK_MS) recheck();
    }

    @Override public void onDestroy() {
        billing = null;
    }

    @Override public String statusLine() {
        Licence.State s = state();
        if (s == Licence.State.FULL_PURCHASED) return null;
        Integer d = daysLeft();
        if (s == Licence.State.FULL_TRIAL) {
            return d == null ? null
                    : "Trial: " + d + (d == 1 ? " day" : " days") + " left";
        }
        return store.confirmed()
                ? "Trial over - read-only until you unlock"
                : "Connect to the internet once to confirm your trial";
    }

    @Override public void onOwnership(boolean owned, @Nullable String priceText, boolean pending) {
        publish();
    }

    private void recheck() {
        lastRecheck = clock.now();
        new Thread(() -> {
            try {
                if (FirebaseApp.getApps(host.getApplicationContext()).isEmpty()) return;
                String id = Settings.Secure.getString(
                        host.getContentResolver(), Settings.Secure.ANDROID_ID);
                if (id == null) return;
                InstallRecord rec = new InstallRecord(
                        FirebaseFirestore.getInstance(), DeviceKey.hash(id));
                InstallRecord.Times t = rec.check();
                if (t == null) return;

                long effectiveFirst = rules.reconcileFirstSeen(store.firstSeen(), t.firstSeenMs);
                store.recordConfirmedFirstSeen(effectiveFirst, t.lastSeenMs);

                if ((t.lastSeenMs - effectiveFirst >= AccessRules.TRIAL_MS) ||
                    (clock.now() - effectiveFirst >= AccessRules.TRIAL_MS)) {
                    store.markExpired();
                }

                main.post(() -> {
                    publish();
                    if (!store.owned() && state() == Licence.State.READ_ONLY) {
                        openUnlock();
                    }
                });
            } catch (Exception e) {
                Log.w(TAG, "recheck failed; continuing with stored values", e);
            }
        }, "opd-trial-check").start();
    }

    private void publish() {
        if (host instanceof OpdActivity) {
            ((OpdActivity) host).notifyLicenceState();
        }
    }
}
