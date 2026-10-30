package com.vinyasvastha.opdrecord;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.JavascriptInterface;

/**
 * Keeps the user's AI API key in app-private storage (shared_prefs/byok.xml) that is excluded
 * from cloud and device-transfer backups (res/xml/backup_rules.xml, data_extraction_rules.xml),
 * instead of WebView localStorage, which Android backs up together with the rest of the app data.
 */
public final class KeyStoreBridge {

    static final String PREFS = "byok";
    private static final String API_KEY = "api_key";

    private final SharedPreferences prefs;

    public KeyStoreBridge(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @JavascriptInterface
    public String getApiKey() {
        return prefs.getString(API_KEY, "");
    }

    @JavascriptInterface
    public boolean setApiKey(String key) {
        return prefs.edit().putString(API_KEY, key == null ? "" : key.trim()).commit();
    }

    @JavascriptInterface
    public boolean clearApiKey() {
        return prefs.edit().remove(API_KEY).commit();
    }
}
