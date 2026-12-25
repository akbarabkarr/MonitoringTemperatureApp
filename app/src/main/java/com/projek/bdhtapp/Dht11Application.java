package com.projek.bdhtapp;

import android.app.Application;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

/**
 * Inisialisasi Firebase secara manual dari BuildConfig.
 *
 * Aplikasi ini sengaja TIDAK memakai plugin google-services dan TIDAK menyimpan
 * google-services.json di repository. Isi FIREBASE_API_KEY, FIREBASE_APP_ID, dan
 * FIREBASE_PROJECT_ID di local.properties (lihat FIREBASE_SETUP.md).
 */
public class Dht11Application extends Application {

    private static boolean firebaseConfigured;

    @Override
    public void onCreate() {
        super.onCreate();
        firebaseConfigured = initializeFirebase();
    }

    private boolean initializeFirebase() {
        if (BuildConfig.FIREBASE_API_KEY.trim().isEmpty()
                || BuildConfig.FIREBASE_APP_ID.trim().isEmpty()
                || BuildConfig.FIREBASE_DATABASE_URL.trim().isEmpty()) {
            return false;
        }

        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseOptions options = new FirebaseOptions.Builder()
                        .setApiKey(BuildConfig.FIREBASE_API_KEY)
                        .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                        .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                        .setDatabaseUrl(BuildConfig.FIREBASE_DATABASE_URL)
                        .build();
                FirebaseApp.initializeApp(this, options);
            }
            return FirebaseApp.getApps(this).size() > 0;
        } catch (Exception exception) {
            return false;
        }
    }

    /**
     * True jika Firebase berhasil diinisialisasi dan siap dipakai.
     */
    public static boolean isFirebaseConfigured() {
        return firebaseConfigured;
    }
}
