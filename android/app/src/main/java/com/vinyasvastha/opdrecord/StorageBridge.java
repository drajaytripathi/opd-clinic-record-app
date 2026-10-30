package com.vinyasvastha.opdrecord;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * StorageBridge manages saving Excel files (.xlsx) and Full Archive Media files (.jpg, .wav)
 * into both app-accessible storage and public Documents:
 *   Documents/OPD_Records/Working/dd_mm_yyyy.xlsx
 *   Documents/OPD_Records/Working/Prescriptions/dd_mm_yyyy_Name_Age_Address_Dx_Mobile.jpg
 *   Documents/OPD_Records/Working/Audio/dd_mm_yyyy_Name_Age_Address_Dx_Mobile.wav
 *   Documents/OPD_Records/Monthly_Data/Month_YYYY.xlsx
 *
 * It also powers non-destructive upload of newly generated records directly to Google Drive.
 */
public final class StorageBridge {

    /** Google Drive app (also declared under &lt;queries&gt; in the manifest so Android 11+ lets us open it). */
    private static final String DRIVE_PACKAGE = "com.google.android.apps.docs";

    private final Activity activity;

    public StorageBridge(Activity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public boolean saveExcelFile(String subfolder, String filename, String base64Data) {
        try {
            byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);

            // 1. Save in app-accessible shared directory for Drive upload & FileProvider
            File appBase = activity.getExternalFilesDir(null);
            if (appBase == null) appBase = activity.getFilesDir();
            File appSubDir = new File(appBase, "OPD_Records/" + subfolder);
            if (!appSubDir.exists()) appSubDir.mkdirs();
            File appFile = new File(appSubDir, filename);
            try (FileOutputStream fos = new FileOutputStream(appFile)) {
                fos.write(bytes);
                fos.flush();
            }

            // 2. Save in public Documents directory for external file managers & PC access
            String savedAt = writePublicFile(Environment.DIRECTORY_DOCUMENTS + "/OPD_Records/" + subfolder, null,
                    filename, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);

            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Saved: " + savedAt + "/" + filename, Toast.LENGTH_SHORT).show()
            );
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Error saving file: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
        return false;
    }

    @JavascriptInterface
    public boolean saveMediaFile(String subfolder, String filename, String base64Data) {
        try {
            byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);

            // 1. Save in app storage for FileProvider and Drive sharing
            File appBase = activity.getExternalFilesDir(null);
            if (appBase == null) appBase = activity.getFilesDir();
            File appSubDir = new File(appBase, "OPD_Records/" + subfolder);
            if (!appSubDir.exists()) appSubDir.mkdirs();
            File appFile = new File(appSubDir, filename);
            try (FileOutputStream fos = new FileOutputStream(appFile)) {
                fos.write(bytes);
                fos.flush();
            }

            // 2. Save in public storage. Documents/ is tried first; if this Android version
            //    refuses media files there, fall back to Pictures/ (photos) or Music/ (audio).
            boolean isAudio = filename.endsWith(".wav");
            String mime = isAudio ? "audio/wav" : "image/jpeg";
            String fallbackRoot = isAudio ? Environment.DIRECTORY_MUSIC : Environment.DIRECTORY_PICTURES;
            writePublicFile(Environment.DIRECTORY_DOCUMENTS + "/OPD_Records/" + subfolder,
                    fallbackRoot + "/OPD_Records/" + subfolder, filename, mime, bytes);

            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Archived: " + filename, Toast.LENGTH_SHORT).show()
            );
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Error archiving media: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
        return false;
    }

    /**
     * Writes bytes to shared storage at relativeDir/filename, overwriting a previous copy this
     * app saved there (so re-exporting today's sheet updates it instead of creating "name (1).xlsx").
     * If the primary folder is rejected by MediaStore, fallbackDir is used. Returns the folder used.
     */
    private String writePublicFile(String relativeDir, String fallbackDir, String filename, String mime, byte[] bytes) throws Exception {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            File targetDir = new File(Environment.getExternalStorageDirectory(), relativeDir);
            if (!targetDir.exists()) targetDir.mkdirs();
            try (FileOutputStream fos = new FileOutputStream(new File(targetDir, filename))) {
                fos.write(bytes);
                fos.flush();
            }
            return relativeDir;
        }
        try {
            writeViaMediaStore(relativeDir, filename, mime, bytes);
            return relativeDir;
        } catch (IllegalArgumentException e) {
            if (fallbackDir == null) throw e;
            writeViaMediaStore(fallbackDir, filename, mime, bytes);
            return fallbackDir;
        }
    }

    private void writeViaMediaStore(String relativeDir, String filename, String mime, byte[] bytes) throws Exception {
        ContentResolver resolver = activity.getContentResolver();
        Uri collection = MediaStore.Files.getContentUri("external");
        Uri target = null;

        try (Cursor c = resolver.query(collection,
                new String[]{MediaStore.MediaColumns._ID},
                MediaStore.MediaColumns.RELATIVE_PATH + "=? AND " + MediaStore.MediaColumns.DISPLAY_NAME + "=?",
                new String[]{relativeDir + "/", filename}, null)) {
            if (c != null && c.moveToFirst()) {
                target = ContentUris.withAppendedId(collection, c.getLong(0));
            }
        }

        if (target == null) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir);
            target = resolver.insert(collection, values);
        }
        if (target == null) throw new IllegalStateException("Could not create " + relativeDir + "/" + filename);

        try (OutputStream os = resolver.openOutputStream(target, "wt")) {
            if (os == null) throw new IllegalStateException("Could not open " + filename);
            os.write(bytes);
            os.flush();
        }
    }

    /** Opens Google Drive's "Save to Drive" screen with the chosen files (account and folder picked there). */
    @JavascriptInterface
    public void uploadToGoogleDrive(String type) {
        try {
            Intent sendIntent = buildSendIntent(type);
            if (sendIntent == null) return;
            Intent driveIntent = new Intent(sendIntent);
            driveIntent.setPackage(DRIVE_PACKAGE);
            try {
                activity.startActivity(driveIntent);
            } catch (ActivityNotFoundException e) {
                activity.runOnUiThread(() ->
                    Toast.makeText(activity, "Google Drive app not found. Install Google Drive, or use \"Share file locally\".", Toast.LENGTH_LONG).show()
                );
            }
        } catch (Exception e) {
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Could not open Google Drive upload: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
    }

    /** Opens the phone's Share screen (WhatsApp, Bluetooth, Quick Share, email...) with the chosen files. */
    @JavascriptInterface
    public void shareFiles(String type) {
        try {
            Intent sendIntent = buildSendIntent(type);
            if (sendIntent == null) return;
            Intent chooser = Intent.createChooser(sendIntent, "Share OPD record files");
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(chooser);
        } catch (Exception e) {
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Could not open Share: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
    }

    /** SEND / SEND_MULTIPLE intent with the files of one type, or null (with a message) if there are none. */
    private Intent buildSendIntent(String type) {
        ArrayList<Uri> uris = new ArrayList<>();
        File baseDir = activity.getExternalFilesDir(null);
        if (baseDir == null) baseDir = activity.getFilesDir();

        List<File> targetDirs = new ArrayList<>();
        if ("working".equalsIgnoreCase(type) || "daily".equalsIgnoreCase(type) || "all".equalsIgnoreCase(type)) {
            targetDirs.add(new File(baseDir, "OPD_Records/Working"));
        }
        if ("monthly".equalsIgnoreCase(type) || "all".equalsIgnoreCase(type)) {
            targetDirs.add(new File(baseDir, "OPD_Records/Monthly_Data"));
        }
        if ("media".equalsIgnoreCase(type) || "all".equalsIgnoreCase(type)) {
            targetDirs.add(new File(baseDir, "OPD_Records/Working/Prescriptions"));
            targetDirs.add(new File(baseDir, "OPD_Records/Working/Audio"));
        }

        for (File dir : targetDirs) {
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles((d, name) ->
                    name.endsWith(".xlsx") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".wav")
                );
                if (files != null) {
                    for (File f : files) {
                        try {
                            Uri uri = androidx.core.content.FileProvider.getUriForFile(
                                    activity,
                                    activity.getPackageName() + ".fileprovider",
                                    f
                            );
                            uris.add(uri);
                        } catch (Exception ignored) {}
                    }
                }
            }
        }

        if (uris.isEmpty()) {
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "No exported files yet. Tap Export first.", Toast.LENGTH_LONG).show()
            );
            return null;
        }

        Intent sendIntent = new Intent();
        if (uris.size() == 1) {
            sendIntent.setAction(Intent.ACTION_SEND);
            sendIntent.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        } else {
            sendIntent.setAction(Intent.ACTION_SEND_MULTIPLE);
            sendIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        }
        sendIntent.setType("*/*");
        sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return sendIntent;
    }

    @JavascriptInterface
    public void openExternalUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Exception e) {
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Could not open browser: " + e.getMessage(), Toast.LENGTH_SHORT).show()
            );
        }
    }
}
