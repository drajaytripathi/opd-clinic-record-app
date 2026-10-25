package com.vinyasvastha.opdrecord;

import android.util.Log;

import androidx.annotation.Nullable;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class InstallRecord {

    private static final String TAG = "InstallRecord";
    private static final long TIMEOUT_S = 15;

    static final class Times {
        final long firstSeenMs;
        final long lastSeenMs;
        Times(long firstSeenMs, long lastSeenMs) {
            this.firstSeenMs = firstSeenMs;
            this.lastSeenMs = lastSeenMs;
        }
    }

    private final DocumentReference doc;

    InstallRecord(FirebaseFirestore db, String deviceHash) {
        FirebaseFirestoreSettings s =
                new FirebaseFirestoreSettings.Builder()
                        .setPersistenceEnabled(false)
                        .build();
        db.setFirestoreSettings(s);
        doc = db.collection("opd_installs").document(deviceHash);
    }

    @Nullable
    Times check() {
        try {
            DocumentSnapshot snap = await(doc.get(Source.SERVER));
            if (snap == null) return null;

            if (!snap.exists()) {
                Map<String, Object> both = new HashMap<>();
                both.put("firstSeen", com.google.firebase.firestore.FieldValue.serverTimestamp());
                both.put("lastSeen", com.google.firebase.firestore.FieldValue.serverTimestamp());
                await(doc.set(both, SetOptions.merge()));
                snap = await(doc.get(Source.SERVER));
                if (snap == null) return null;
            }

            Timestamp first = snap.getTimestamp("firstSeen");
            Timestamp last = snap.getTimestamp("lastSeen");

            Map<String, Object> touch = new HashMap<>();
            touch.put("lastSeen", com.google.firebase.firestore.FieldValue.serverTimestamp());
            await(doc.set(touch, SetOptions.merge()));

            if (first == null || last == null) return null;
            return new Times(first.toDate().getTime(), last.toDate().getTime());

        } catch (Exception e) {
            Log.w(TAG, "trial check failed; staying offline-friendly", e);
            return null;
        }
    }

    @Nullable
    private static <T> T await(Task<T> task) {
        try {
            return Tasks.await(task, TIMEOUT_S, TimeUnit.SECONDS);
        } catch (Exception e) {
            return null;
        }
    }
}
