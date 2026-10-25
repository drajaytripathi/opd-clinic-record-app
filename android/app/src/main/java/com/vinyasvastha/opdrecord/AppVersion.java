package com.vinyasvastha.opdrecord;

import android.webkit.JavascriptInterface;

public class AppVersion {

    @JavascriptInterface
    public String get() { return BuildConfig.VERSION_NAME; }

    @JavascriptInterface
    public int code() { return BuildConfig.VERSION_CODE; }
}
