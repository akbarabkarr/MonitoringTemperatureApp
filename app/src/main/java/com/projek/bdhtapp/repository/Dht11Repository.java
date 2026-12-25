package com.projek.bdhtapp.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.projek.bdhtapp.Dht11Application;
import com.projek.bdhtapp.model.Dht11Model;

import java.util.ArrayList;
import java.util.List;

/**
 * Repository Pattern: satu-satunya pintu masuk ke Firebase Realtime Database.
 *
 * Memantau 9 path yang ditentukan dan menggabungkannya menjadi satu Dht11Model.
 * Penulisan pengaturan sensor juga dilakukan di sini.
 */
public class Dht11Repository {

    public static final String PATH_BASE = "dht11/device_001";
    public static final String PATH_SUHU = PATH_BASE + "/sensor/suhu";
    public static final String PATH_KELEMBAPAN = PATH_BASE + "/sensor/kelembapan";
    public static final String PATH_KONDISI = PATH_BASE + "/sensor/kondisi";
    public static final String PATH_LAMPU_1 = PATH_BASE + "/aktuator/lampu_1";
    public static final String PATH_LAMPU_2 = PATH_BASE + "/aktuator/lampu_2";
    public static final String PATH_KONEKSI = PATH_BASE + "/status/koneksi";
    public static final String PATH_PEMBARUAN_TERAKHIR = PATH_BASE + "/status/pembaruan_terakhir";
    public static final String PATH_SENSOR_ERROR = PATH_BASE + "/status/sensor_error";
    public static final String PATH_SENSOR_AKTIF = PATH_BASE + "/pengaturan/sensor_aktif";

    public interface SettingsCallback {
        void onResult(boolean success, @Nullable String message);
    }

    private final MutableLiveData<Dht11Model> deviceLiveData = new MutableLiveData<>(new Dht11Model());
    private final MutableLiveData<Boolean> firebaseConnected = new MutableLiveData<>();
    private final MutableLiveData<String> readError = new MutableLiveData<>();
    private final MutableLiveData<Boolean> firebaseConfigured = new MutableLiveData<>();
    private final List<ValueEventListener> listeners = new ArrayList<>();
    private final List<DatabaseReference> references = new ArrayList<>();

    @Nullable
    private FirebaseDatabase database;
    private Dht11Model state = new Dht11Model();
    private boolean started;
    private boolean errorReported;

    public Dht11Repository() {
        boolean configured = Dht11Application.isFirebaseConfigured();
        firebaseConfigured.setValue(configured);
        if (!configured) {
            return;
        }
        try {
            database = FirebaseDatabase.getInstance();
            start();
        } catch (Exception exception) {
            database = null;
            firebaseConfigured.setValue(false);
        }
    }

    public LiveData<Dht11Model> getDevice() {
        return deviceLiveData;
    }

    public LiveData<Boolean> getFirebaseConnected() {
        return firebaseConnected;
    }

    public LiveData<Boolean> getFirebaseConfigured() {
        return firebaseConfigured;
    }

    public LiveData<String> getReadError() {
        return readError;
    }

    public boolean isFirebaseAvailable() {
        return database != null;
    }

    private void start() {
        if (database == null || started) {
            return;
        }
        started = true;

        // Status koneksi aplikasi ke Firebase (bukan status ESP8266).
        DatabaseReference connectedRef = database.getReference(".info/connected");
        ValueEventListener connectedListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Boolean connected = snapshot.getValue(Boolean.class);
                firebaseConnected.postValue(Boolean.TRUE.equals(connected));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                firebaseConnected.postValue(false);
            }
        };
        connectedRef.addValueEventListener(connectedListener);
        references.add(connectedRef);
        listeners.add(connectedListener);

        listen(PATH_SUHU, snapshot -> {
            state = state.copy();
            state.setSuhu(toDouble(snapshot.getValue()));
            markDataReceived(snapshot);
        });

        listen(PATH_KELEMBAPAN, snapshot -> {
            state = state.copy();
            state.setKelembapan(toDouble(snapshot.getValue()));
            markDataReceived(snapshot);
        });

        listen(PATH_KONDISI, snapshot -> {
            state = state.copy();
            state.setKondisi(snapshot.getValue(String.class));
            markDataReceived(snapshot);
        });

        listen(PATH_LAMPU_1, snapshot -> {
            state = state.copy();
            state.setLampu1(toBoolean(snapshot.getValue()));
            markDataReceived(snapshot);
        });

        listen(PATH_LAMPU_2, snapshot -> {
            state = state.copy();
            state.setLampu2(toBoolean(snapshot.getValue()));
            markDataReceived(snapshot);
        });

        listen(PATH_KONEKSI, snapshot -> {
            state = state.copy();
            state.setKoneksi(snapshot.getValue(String.class));
            markDataReceived(snapshot);
        });

        listen(PATH_PEMBARUAN_TERAKHIR, snapshot -> {
            state = state.copy();
            state.setPembaruanTerakhir(toLong(snapshot.getValue()));
            markDataReceived(snapshot);
        });

        listen(PATH_SENSOR_ERROR, snapshot -> {
            state = state.copy();
            state.setSensorError(toBoolean(snapshot.getValue()));
            markDataReceived(snapshot);
        });

        listen(PATH_SENSOR_AKTIF, snapshot -> {
            state = state.copy();
            state.setSensorAktif(toBoolean(snapshot.getValue()));
            markDataReceived(snapshot);
        });
    }

    private interface SnapshotHandler {
        void onSnapshot(DataSnapshot snapshot);
    }

    private void listen(String path, SnapshotHandler handler) {
        if (database == null) {
            return;
        }
        DatabaseReference reference = database.getReference(path);
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                handler.onSnapshot(snapshot);
                deviceLiveData.postValue(state);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (!errorReported) {
                    errorReported = true;
                    readError.postValue(describeError(error));
                }
            }
        };
        reference.addValueEventListener(listener);
        references.add(reference);
        listeners.add(listener);
    }

    private void markDataReceived(DataSnapshot snapshot) {
        if (snapshot.exists()) {
            state.setDataReceived(true);
        }
    }

    /**
     * Menulis pengaturan sensor ke /dht11/device_001/pengaturan/sensor_aktif.
     * Callback selalu dipanggil di main thread.
     */
    public void setSensorActive(boolean active, @NonNull SettingsCallback callback) {
        if (database == null) {
            callback.onResult(false, "Firebase belum dikonfigurasi atau tidak tersedia.");
            return;
        }
        database.getReference(PATH_SENSOR_AKTIF)
                .setValue(active)
                .addOnSuccessListener(unused -> callback.onResult(true, null))
                .addOnFailureListener(exception ->
                        callback.onResult(false, exception.getLocalizedMessage()));
    }

    /**
     * Melepas seluruh listener. Dipanggil saat ViewModel dihancurkan.
     */
    public void stop() {
        for (int i = 0; i < listeners.size(); i++) {
            references.get(i).removeEventListener(listeners.get(i));
        }
        listeners.clear();
        references.clear();
        started = false;
    }

    private String describeError(DatabaseError error) {
        if (error.getCode() == DatabaseError.PERMISSION_DENIED) {
            return "Akses database ditolak. Periksa rules Firebase Realtime Database.";
        }
        if (error.getCode() == DatabaseError.DISCONNECTED) {
            return "Koneksi ke Firebase terputus.";
        }
        String message = error.getMessage();
        return message == null || message.trim().isEmpty()
                ? "Gagal membaca data dari Firebase."
                : "Gagal membaca data: " + message;
    }

    @Nullable
    private static Double toDouble(@Nullable Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static Long toLong(@Nullable Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static Boolean toBoolean(@Nullable Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof String) {
            String text = ((String) value).trim();
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text)) {
                return false;
            }
        }
        return null;
    }
}
