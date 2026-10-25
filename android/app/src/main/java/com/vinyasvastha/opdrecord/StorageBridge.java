package com.vinyasvastha.opdrecord;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/OPD_Records/" + subfolder);

                Uri uri = activity.getContentResolver().insert(MediaStore.Files.getContentUri("external"), values);
                if (uri != null) {
                    try (OutputStream os = activity.getContentResolver().openOutputStream(uri, "rwt")) {
                        if (os != null) {
                            os.write(bytes);
                            os.flush();
                        }
                    }
                }
            } else {
                File docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
                File targetDir = new File(docsDir, "OPD_Records/" + subfolder);
                if (!targetDir.exists()) targetDir.mkdirs();
                File targetFile = new File(targetDir, filename);
                try (FileOutputStream fos = new FileOutputStream(targetFile)) {
                    fos.write(bytes);
                    fos.flush();
                }
            }

            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Saved: Documents/OPD_Records/" + subfolder + "/" + filename, Toast.LENGTH_SHORT).show()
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

            // 2. Save in public storage
            String mime = filename.endsWith(".wav") ? "audio/wav" : "image/jpeg";
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
                values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/OPD_Records/" + subfolder);

                Uri uri = activity.getContentResolver().insert(MediaStore.Files.getContentUri("external"), values);
                if (uri != null) {
                    try (OutputStream os = activity.getContentResolver().openOutputStream(uri, "rwt")) {
                        if (os != null) {
                            os.write(bytes);
                            os.flush();
                        }
                    }
                }
            } else {
                File docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
                File targetDir = new File(docsDir, "OPD_Records/" + subfolder);
                if (!targetDir.exists()) targetDir.mkdirs();
                File targetFile = new File(targetDir, filename);
                try (FileOutputStream fos = new FileOutputStream(targetFile)) {
                    fos.write(bytes);
                    fos.flush();
                }
            }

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

    @JavascriptInterface
    public void uploadToGoogleDrive(String type) {
        try {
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
                    Toast.makeText(activity, "No exported clinic files found yet to upload.", Toast.LENGTH_LONG).show()
                );
                return;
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

            // Attempt direct launch of Google Drive Save activity
            Intent driveIntent = new Intent(sendIntent);
            driveIntent.setPackage("com.google.android.apps.docs");

            PackageManager pm = activity.getPackageManager();
            if (driveIntent.resolveActivity(pm) != null) {
                activity.startActivity(driveIntent);
                activity.runOnUiThread(() ->
                    Toast.makeText(activity, "Opening Google Drive: select folder (" + uris.size() + " files)", Toast.LENGTH_SHORT).show()
                );
            } else {
                Intent chooser = Intent.createChooser(sendIntent, "Upload " + uris.size() + " OPD Record(s) to Google Drive");
                activity.startActivity(chooser);
            }
        } catch (Exception e) {
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Could not open Google Drive upload: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
    }

    @JavascriptInterface
    public void openExternalUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(activity, "Could not open browser: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
