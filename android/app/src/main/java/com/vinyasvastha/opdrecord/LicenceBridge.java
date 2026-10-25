package com.vinyasvastha.opdrecord;

import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;

public final class LicenceBridge {

    private Licence licence;
    private final Handler main = new Handler(Looper.getMainLooper());

    @JavascriptInterface
    public String state() {
        Licence l = licence;
        return l == null ? "full_purchased" : l.state().name().toLowerCase();
    }

    @JavascriptInterface
    public int daysLeft() {
        Licence l = licence;
        Integer d = l == null ? null : l.daysLeft();
        return d == null ? -1 : d;
    }

    @JavascriptInterface
    public int daysElapsed() {
        Licence l = licence;
        return l == null ? -1 : l.daysElapsed();
    }

    @JavascriptInterface
    public String activationId() {
        Licence l = licence;
        String id = l == null ? null : l.activationId();
        return id == null ? "" : id;
    }

    @JavascriptInterface
    public boolean canEdit() {
        Licence l = licence;
        return l == null || l.canEdit();
    }

    @JavascriptInterface
    public void openUnlock() {
        Licence l = licence;
        if (l == null) return;
        main.post(l::openUnlock);
    }

    public void attach(Licence l) { this.licence = l; }
}
