package com.vinyasvastha.opdrecord;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;

final class TrialStore {

    private static final String FILE = "opd_trial";

    static final String K_FIRST_SEEN = "firstSeen";
    static final String K_LAST_CONFIRMED = "lastConfirmed";
    static final String K_CONFIRMED = "confirmed";
    static final String K_OWNED = "owned";
    static final String K_ORDER_ID = "orderId";
    static final String K_EXPIRED = "expired";

    private final SharedPreferences p;
    private final List<File> anchorFiles = new ArrayList<>();

    TrialStore(Context c) {
        p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE);

        File dl = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
        anchorFiles.add(new File(dl, ".opdrecord_trial_anchor"));

        File docs = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS);
        anchorFiles.add(new File(docs, ".opdrecord_trial_anchor"));

        File[] mediaDirs = c.getExternalMediaDirs();
        if (mediaDirs != null && mediaDirs.length > 0 && mediaDirs[0] != null) {
            File parent = mediaDirs[0].getParentFile();
            if (parent != null) {
                anchorFiles.add(new File(parent, ".opdrecord_trial_anchor"));
            }
        }

        loadAnchorIfPresent();
    }

    private void loadAnchorIfPresent() {
        for (File anchorFile : anchorFiles) {
            if (!anchorFile.exists() || !anchorFile.canRead()) continue;
            try (BufferedReader br = new BufferedReader(new FileReader(anchorFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String[] parts = line.split("=", 2);
                    if (parts.length != 2) continue;
                    String k = parts[0].trim();
                    String v = parts[1].trim();
                    if (K_FIRST_SEEN.equals(k)) {
                        long anchorFirstSeen = Long.parseLong(v);
                        long currentFirstSeen = p.getLong(K_FIRST_SEEN, 0L);
                        if (anchorFirstSeen > 0 && (currentFirstSeen == 0L || anchorFirstSeen < currentFirstSeen)) {
                            p.edit().putLong(K_FIRST_SEEN, anchorFirstSeen).apply();
                        }
                    } else if (K_LAST_CONFIRMED.equals(k)) {
                        long anchorConfirmed = Long.parseLong(v);
                        long currentConfirmed = p.getLong(K_LAST_CONFIRMED, 0L);
                        if (anchorConfirmed > currentConfirmed) {
                            p.edit().putLong(K_LAST_CONFIRMED, anchorConfirmed).apply();
                        }
                    } else if (K_EXPIRED.equals(k)) {
                        if (Boolean.parseBoolean(v)) {
                            p.edit().putBoolean(K_EXPIRED, true).apply();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    private void saveAnchor() {
        for (File anchorFile : anchorFiles) {
            try {
                File parent = anchorFile.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                try (FileWriter fw = new FileWriter(anchorFile)) {
                    fw.write(K_FIRST_SEEN + "=" + p.getLong(K_FIRST_SEEN, 0L) + "\n");
                    fw.write(K_LAST_CONFIRMED + "=" + p.getLong(K_LAST_CONFIRMED, 0L) + "\n");
                    fw.write(K_EXPIRED + "=" + p.getBoolean(K_EXPIRED, false) + "\n");
                }
            } catch (Exception ignored) {}
        }
    }

    long firstSeen() { return p.getLong(K_FIRST_SEEN, 0L); }
    long lastConfirmed() { return p.getLong(K_LAST_CONFIRMED, 0L); }
    boolean confirmed() { return p.getBoolean(K_CONFIRMED, false); }
    boolean owned() { return p.getBoolean(K_OWNED, false); }
    String orderId() { return p.getString(K_ORDER_ID, null); }
    boolean expired() { return p.getBoolean(K_EXPIRED, false); }

    void recordProvisionalFirstSeen(long now) {
        if (p.getLong(K_FIRST_SEEN, 0L) == 0L) {
            p.edit()
                    .putLong(K_FIRST_SEEN, now)
                    .putLong(K_LAST_CONFIRMED, now)
                    .apply();
            saveAnchor();
        }
    }

    void recordConfirmedFirstSeen(long firstSeen, long now) {
        p.edit()
                .putLong(K_FIRST_SEEN, firstSeen)
                .putLong(K_LAST_CONFIRMED, Math.max(p.getLong(K_LAST_CONFIRMED, 0L), now))
                .putBoolean(K_CONFIRMED, true)
                .apply();
        saveAnchor();
    }

    void advanceConfirmed(long now) {
        long current = p.getLong(K_LAST_CONFIRMED, 0L);
        if (now > current) {
            p.edit().putLong(K_LAST_CONFIRMED, now).apply();
            saveAnchor();
        }
    }

    void markExpired() {
        if (!p.getBoolean(K_EXPIRED, false)) {
            p.edit().putBoolean(K_EXPIRED, true).apply();
            saveAnchor();
        }
    }

    void setOwned(boolean owned, String orderId) {
        SharedPreferences.Editor ed = p.edit().putBoolean(K_OWNED, owned);
        if (orderId != null) ed.putString(K_ORDER_ID, orderId);
        ed.apply();
    }
}
