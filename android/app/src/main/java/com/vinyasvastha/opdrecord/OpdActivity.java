package com.vinyasvastha.opdrecord;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.webkit.ConsoleMessage;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.provider.MediaStore;

import androidx.webkit.WebViewAssetLoader;

import java.io.File;
import org.json.JSONObject;

public class OpdActivity extends Activity {

    protected WebView web;
    protected Handler handler = new Handler(Looper.getMainLooper());
    protected Licence licence;
    protected LicenceBridge licenceBridge = new LicenceBridge();
    protected ValueCallback<Uri[]> fileChooserCallback;
    protected Uri cameraPhotoUri;

    private static final int REQ_PERMISSIONS = 2001;
    private static final int REQ_FILE_PICKER = 2002;
    private static final int REQ_CAMERA = 2003;
    private static final int REQ_WEB_PERMISSION = 2004;

    private PermissionRequest pendingWebPermission;

    // The UI is served from a real https origin (not file://) so that IndexedDB,
    // localStorage, getUserMedia and fetch() all behave like a normal secure web page.
    private static final String APP_HOST = "appassets.androidplatform.net";
    private static final String APP_URL = "https://" + APP_HOST + "/assets/opd-app.html";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        licence = LicenceFactory.create(this);
        licenceBridge.attach(licence);
        requestAppPermissions();
        showSplash();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (licence != null) {
            licence.onResume();
            notifyLicenceState();
        }
    }

    @Override
    protected void onDestroy() {
        if (licence != null) {
            licence.onDestroy();
        }
        if (web != null) {
            try {
                web.destroy();
            } catch (Exception ignored) {}
            web = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private void requestAppPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] permissions = {
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            };
            boolean needsRequest = false;
            for (String p : permissions) {
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                    needsRequest = true;
                    break;
                }
            }
            if (needsRequest) {
                requestPermissions(permissions, REQ_PERMISSIONS);
            }
        }
    }

    private void showSplash() {
        LinearLayout splash = new LinearLayout(this);
        splash.setOrientation(LinearLayout.VERTICAL);
        splash.setGravity(Gravity.CENTER);
        splash.setBackgroundColor(Color.rgb(10, 37, 64)); // Dark Navy
        splash.setFitsSystemWindows(true);
        splash.setPadding(dp(32), dp(32), dp(32), dp(32));

        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.logo);
        iv.setAdjustViewBounds(true);
        int logoSize = dp(180);
        splash.addView(iv, new LinearLayout.LayoutParams(logoSize, logoSize));

        TextView title = new TextView(this);
        title.setText("OPD Clinic Record\nTeam Vinyasvastha Foundation\nA movement for better shared future");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(24), 0, 0);
        splash.addView(title);

        setContentView(splash);
        handler.postDelayed(this::loadApp, 1200);
    }

    private void loadApp() {
        // Never allow USB inspection of the pages (they hold the API key and patient records).
        WebView.setWebContentsDebuggingEnabled(false);
        web = new WebView(this);
        // Keep the API key and patient fields away from autofill / password-manager services.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            web.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        }
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setSaveFormData(false);

        final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .setDomain(APP_HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        web.addJavascriptInterface(licenceBridge, "opdLicence");
        web.addJavascriptInterface(new StorageBridge(this), "storageBridge");
        web.addJavascriptInterface(new AppVersion(), "appVersion");
        web.addJavascriptInterface(new KeyStoreBridge(this), "keyStore");

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage cm) {
                Log.d("OPD_WEB", redactSecrets(cm.message()) + " (line " + cm.lineNumber() + ")");
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileChooserCallback != null) {
                    fileChooserCallback.onReceiveValue(null);
                }
                fileChooserCallback = cb;
                try {
                    File photoFile = new File(getCacheDir(), "temp_prescription_cam.jpg");
                    if (photoFile.exists()) {
                        photoFile.delete();
                    }
                    cameraPhotoUri = androidx.core.content.FileProvider.getUriForFile(
                            OpdActivity.this,
                            getPackageName() + ".fileprovider",
                            photoFile
                    );

                    Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
                    takePictureIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);

                    boolean isCapture = params.isCaptureEnabled();
                    if (isCapture) {
                        // Immediate direct camera launch!
                        startActivityForResult(takePictureIntent, REQ_CAMERA);
                        return true;
                    }

                    // Not explicit capture: provide chooser with Camera option alongside Gallery
                    Intent contentSelectionIntent = params.createIntent();
                    Intent chooserIntent = new Intent(Intent.ACTION_CHOOSER);
                    chooserIntent.putExtra(Intent.EXTRA_INTENT, contentSelectionIntent);
                    chooserIntent.putExtra(Intent.EXTRA_TITLE, "Select Prescription Source");
                    chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{takePictureIntent});
                    startActivityForResult(chooserIntent, REQ_FILE_PICKER);
                } catch (Exception e) {
                    fileChooserCallback = null;
                    Toast.makeText(OpdActivity.this, "Error opening camera/files: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> handleWebPermissionRequest(request));
            }
        });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (APP_HOST.equals(request.getUrl().getHost())) {
                    return false;
                }
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        return true;
                    } catch (Exception ignored) {}
                }
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                notifyLicenceState();
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 37, 64));
        root.setFitsSystemWindows(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                v.setPadding(0, top, 0, bottom);
                return insets.consumeSystemWindowInsets();
            });
        }

        root.addView(web, new LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
        ));

        web.loadUrl(APP_URL);
        setContentView(root);
    }

    public void notifyLicenceState() {
        if (web == null || licence == null) return;
        try {
            JSONObject obj = new JSONObject();
            obj.put("state", licence.state().name().toLowerCase());
            obj.put("daysLeft", licence.daysLeft() == null ? -1 : licence.daysLeft());
            obj.put("daysElapsed", licence.daysElapsed());
            obj.put("activationId", licence.activationId() == null ? "" : licence.activationId());
            obj.put("statusLine", licence.statusLine() == null ? "" : licence.statusLine());
            obj.put("canEdit", licence.canEdit());

            String js = "window.onLicenceStateJson && window.onLicenceStateJson(" + JSONObject.quote(obj.toString()) + ");";
            web.evaluateJavascript(js, null);
        } catch (Exception ignored) {}
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_CAMERA) {
            if (fileChooserCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && cameraPhotoUri != null) {
                    File f = new File(getCacheDir(), "temp_prescription_cam.jpg");
                    if (f.exists() && f.length() > 0) {
                        results = new Uri[]{cameraPhotoUri};
                    }
                }
                fileChooserCallback.onReceiveValue(results);
                fileChooserCallback = null;
            }
        } else if (requestCode == REQ_FILE_PICKER) {
            if (fileChooserCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK) {
                    if (data == null || (data.getData() == null && data.getClipData() == null)) {
                        if (cameraPhotoUri != null) {
                            File f = new File(getCacheDir(), "temp_prescription_cam.jpg");
                            if (f.exists() && f.length() > 0) {
                                results = new Uri[]{cameraPhotoUri};
                            }
                        }
                    } else if (data.getData() != null) {
                        results = new Uri[]{data.getData()};
                    } else if (data.getClipData() != null) {
                        int count = data.getClipData().getItemCount();
                        results = new Uri[count];
                        for (int i = 0; i < count; i++) {
                            results[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    }
                }
                fileChooserCallback.onReceiveValue(results);
                fileChooserCallback = null;
            }
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    /**
     * The page asked for the mic/camera. Grant it if Android already allows it; otherwise ask the
     * user now and grant (or deny) once they answer, instead of letting getUserMedia fail.
     */
    private void handleWebPermissionRequest(PermissionRequest request) {
        java.util.List<String> needed = new java.util.ArrayList<>();
        for (String res : request.getResources()) {
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) needed.add(Manifest.permission.RECORD_AUDIO);
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)) needed.add(Manifest.permission.CAMERA);
        }
        java.util.List<String> missing = new java.util.ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (String p : needed) {
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) missing.add(p);
            }
        }
        if (missing.isEmpty()) {
            request.grant(request.getResources());
            return;
        }
        if (pendingWebPermission != null) pendingWebPermission.deny();
        pendingWebPermission = request;
        requestPermissions(missing.toArray(new String[0]), REQ_WEB_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_WEB_PERMISSION || pendingWebPermission == null) return;
        boolean allGranted = grantResults.length > 0;
        for (int r : grantResults) {
            if (r != PackageManager.PERMISSION_GRANTED) allGranted = false;
        }
        if (allGranted) {
            pendingWebPermission.grant(pendingWebPermission.getResources());
        } else {
            pendingWebPermission.deny();
            Toast.makeText(this, "Microphone/camera permission is off. Enable it in Settings > Apps > OPD Clinic Record > Permissions.", Toast.LENGTH_LONG).show();
        }
        pendingWebPermission = null;
    }

    /** Blanks out API keys and tokens so they never reach the phone's system log (Logcat). */
    static String redactSecrets(String s) {
        if (s == null) return "";
        return s.replaceAll("AIza[0-9A-Za-z_\\-]{20,}", "AIza...REDACTED")
                .replaceAll("([?&]key=)[^&\\s'\"]+", "$1REDACTED")
                .replaceAll("\\bsk-[A-Za-z0-9*_\\-]{4,}", "sk-...REDACTED")
                .replaceAll("(?i)(Bearer\\s+)[A-Za-z0-9._\\-]{8,}", "$1REDACTED");
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
