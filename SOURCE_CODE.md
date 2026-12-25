# Source Code Lengkap - DHT11 Monitoring

Package: com.projek.bdhtapp - Java + XML + Material 3 + Firebase RTDB

## app/src/main/java/com/projek/bdhtapp/ui/MainActivity.java

```java
package com.projek.bdhtapp.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.ColorInt;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.projek.bdhtapp.R;
import com.projek.bdhtapp.model.Dht11Model;
import com.projek.bdhtapp.utils.DateTimeUtils;
import com.projek.bdhtapp.viewmodel.Dht11ViewModel;

import java.util.Locale;

/**
 * Satu-satunya Activity. Mengamati LiveData dari ViewModel dan merender
 * seluruh state: data normal, Firebase terputus, ESP offline, sensor nonaktif,
 * sensor error, data kosong, dan gagal menulis pengaturan.
 */
public class MainActivity extends AppCompatActivity {

    private Dht11ViewModel viewModel;

    private LinearLayout connectionChip;
    private View connectionDot;
    private TextView connectionText;
    private LinearProgressIndicator loadingIndicator;
    private View configErrorCard;
    private View firebaseBanner;
    private View sensorErrorCard;
    private View sensorInactiveCard;

    private GaugeView gauge;
    private LinearLayout conditionChip;
    private View conditionDot;
    private TextView conditionText;
    private TextView conditionSource;
    private TextView humidityValue;

    private ImageView lamp1Icon;
    private ImageView lamp2Icon;
    private TextView lamp1Status;
    private TextView lamp2Status;

    private TextView sensorStateTitle;
    private TextView sensorStateDesc;
    private MaterialSwitch sensorSwitch;

    private TextView lastUpdateValue;
    private TextView lastUpdateStatus;

    private View root;

    private final Handler tickerHandler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            renderLastUpdate(lastDevice);
            tickerHandler.postDelayed(this, 1000L);
        }
    };

    private boolean suppressSwitchListener;
    private boolean hasReadError;
    private Dht11Model lastDevice = new Dht11Model();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        viewModel = new ViewModelProvider(this).get(Dht11ViewModel.class);

        bindViews();
        applyWindowInsets();
        configureWindowBars();
        setupSwitch();
        observeViewModel();

        render(viewModel.getDevice().getValue());
    }

    private void bindViews() {
        root = findViewById(R.id.root);
        connectionChip = findViewById(R.id.connectionChip);
        connectionDot = findViewById(R.id.connectionDot);
        connectionText = findViewById(R.id.connectionText);
        loadingIndicator = findViewById(R.id.loadingIndicator);
        configErrorCard = findViewById(R.id.configErrorCard);
        firebaseBanner = findViewById(R.id.firebaseBanner);
        sensorErrorCard = findViewById(R.id.sensorErrorCard);
        sensorInactiveCard = findViewById(R.id.sensorInactiveCard);

        gauge = findViewById(R.id.gauge);
        conditionChip = findViewById(R.id.conditionChip);
        conditionDot = findViewById(R.id.conditionDot);
        conditionText = findViewById(R.id.conditionText);
        conditionSource = findViewById(R.id.conditionSource);
        humidityValue = findViewById(R.id.humidityValue);

        lamp1Icon = findViewById(R.id.lamp1Icon);
        lamp2Icon = findViewById(R.id.lamp2Icon);
        lamp1Status = findViewById(R.id.lamp1Status);
        lamp2Status = findViewById(R.id.lamp2Status);

        sensorStateTitle = findViewById(R.id.sensorStateTitle);
        sensorStateDesc = findViewById(R.id.sensorStateDesc);
        sensorSwitch = findViewById(R.id.sensorSwitch);

        lastUpdateValue = findViewById(R.id.lastUpdateValue);
        lastUpdateStatus = findViewById(R.id.lastUpdateStatus);
    }

    private void applyWindowInsets() {
        final int startLeft = root.getPaddingLeft();
        final int startTop = root.getPaddingTop();
        final int startRight = root.getPaddingRight();
        final int startBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(
                    startLeft + insets.left,
                    startTop + insets.top,
                    startRight + insets.right,
                    startBottom + insets.bottom);
            return windowInsets;
        });
    }

    private void configureWindowBars() {
        boolean nightMode = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(!nightMode);
        controller.setAppearanceLightNavigationBars(!nightMode);
    }

    private void setupSwitch() {
        sensorSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (suppressSwitchListener) {
                return;
            }

            if (isChecked) {
                viewModel.setSensorActive(true);
                return;
            }

            // Pengguna mencoba mematikan sensor: kembalikan dulu tampilan switch,
            // lalu minta konfirmasi. Switch baru berubah setelah dikonfirmasi.
            setSwitchChecked(true);
            showDisableConfirmation();
        });
    }

    private void showDisableConfirmation() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sensor_disable_dialog_title)
                .setMessage(R.string.sensor_disable_dialog_message)
                .setNegativeButton(R.string.sensor_disable_cancel, null)
                .setPositiveButton(R.string.sensor_disable_confirm, (dialog, which) -> {
                    setSwitchChecked(false);
                    viewModel.setSensorActive(false);
                })
                .show();
    }

    private void setSwitchChecked(boolean checked) {
        suppressSwitchListener = true;
        sensorSwitch.setChecked(checked);
        suppressSwitchListener = false;
    }

    private void observeViewModel() {
        viewModel.getDevice().observe(this, this::render);

        viewModel.getFirebaseConnected().observe(this, connected -> render(viewModel.getDevice().getValue()));

        viewModel.getFirebaseConfigured().observe(this, configured -> render(viewModel.getDevice().getValue()));

        viewModel.getWriteInProgress().observe(this, inProgress -> {
            boolean busy = Boolean.TRUE.equals(inProgress);
            sensorSwitch.setEnabled(!busy && canToggle());
            if (busy) {
                sensorStateDesc.setText(R.string.sensor_write_in_progress);
            } else {
                renderSensorControl(lastDevice);
            }
        });

        viewModel.getWriteResult().observe(this, event -> {
            if (event == null) {
                return;
            }
            Boolean success = event.getContentIfNotHandled();
            if (success == null) {
                return;
            }
            if (success) {
                showMessage(getString(R.string.sensor_write_success));
            } else {
                // Kembalikan switch ke status terakhir yang berhasil dibaca.
                Dht11Model current = viewModel.getDevice().getValue();
                setSwitchChecked(current != null && current.isSensorEnabled());
            }
        });

        viewModel.getWriteError().observe(this, event -> {
            if (event == null) {
                return;
            }
            String message = event.getContentIfNotHandled();
            if (message == null) {
                return;
            }
            showMessage(message);
        });

        viewModel.getReadError().observe(this, message -> {
            if (message != null) {
                hasReadError = true;
                showMessage(message);
                render(viewModel.getDevice().getValue());
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        tickerHandler.post(ticker);
    }

    @Override
    protected void onStop() {
        tickerHandler.removeCallbacks(ticker);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        tickerHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ================= RENDERING =================

    private void render(@Nullable Dht11Model model) {
        if (model == null) {
            model = new Dht11Model();
        }
        lastDevice = model;

        boolean configured = Boolean.TRUE.equals(viewModel.getFirebaseConfigured().getValue());
        Boolean connectedValue = viewModel.getFirebaseConnected().getValue();
        boolean connected = Boolean.TRUE.equals(connectedValue);

        configErrorCard.setVisibility(configured ? View.GONE : View.VISIBLE);
        firebaseBanner.setVisibility(configured && Boolean.FALSE.equals(connectedValue)
                ? View.VISIBLE : View.GONE);

        boolean hasData = model.isDataReceived();
        boolean loading = configured && !hasData && !hasReadError
                && !Boolean.FALSE.equals(connectedValue);
        loadingIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);

        boolean sensorError = model.hasSensorError();
        boolean inactive = model.hasSensorStatus() && !model.isSensorEnabled();

        sensorErrorCard.setVisibility(sensorError ? View.VISIBLE : View.GONE);
        sensorInactiveCard.setVisibility(inactive && !sensorError ? View.VISIBLE : View.GONE);

        renderConnection(model, connected);
        renderGauge(model, sensorError, inactive);
        renderHumidity(model, sensorError);
        renderLamp(lamp1Icon, lamp1Status, model.getLampu1());
        renderLamp(lamp2Icon, lamp2Status, model.getLampu2());
        renderSensorControl(model);
        renderLastUpdate(model);
    }

    private void renderConnection(Dht11Model model, boolean firebaseConnected) {
        int background;
        int foreground;
        String label;

        if (firebaseConnected && model.isEspOnline()) {
            label = getString(R.string.status_online);
            background = ContextCompat.getColor(this, R.color.success_container);
            foreground = ContextCompat.getColor(this, R.color.success);
        } else if (firebaseConnected && model.isEspOffline()) {
            label = getString(R.string.status_offline);
            background = ContextCompat.getColor(this, R.color.danger_container);
            foreground = ContextCompat.getColor(this, R.color.danger);
        } else {
            label = getString(R.string.status_unknown);
            background = ContextCompat.getColor(this, R.color.neutral_container);
            foreground = ContextCompat.getColor(this, R.color.on_surface_variant);
        }

        connectionText.setText(label);
        tintChip(connectionChip, connectionDot, connectionText, background, foreground);
    }

    private void renderGauge(Dht11Model model, boolean sensorError, boolean inactive) {
        boolean showTemperature = model.hasSuhu() && !sensorError;
        if (showTemperature) {
            gauge.setTemperature(model.getSuhu(), true);
        } else {
            gauge.clearTemperature();
        }

        int level = showTemperature ? model.getTemperatureLevel() : Dht11Model.LEVEL_UNKNOWN;
        int background;
        int foreground;
        String label;

        switch (level) {
            case Dht11Model.LEVEL_NORMAL:
                label = getString(R.string.condition_normal);
                background = ContextCompat.getColor(this, R.color.success_container);
                foreground = ContextCompat.getColor(this, R.color.success);
                break;
            case Dht11Model.LEVEL_WARM:
                label = getString(R.string.condition_warm);
                background = ContextCompat.getColor(this, R.color.warning_container);
                foreground = ContextCompat.getColor(this, R.color.warning);
                break;
            case Dht11Model.LEVEL_HIGH:
                label = getString(R.string.condition_high);
                background = ContextCompat.getColor(this, R.color.danger_container);
                foreground = ContextCompat.getColor(this, R.color.danger);
                break;
            default:
                label = getString(R.string.condition_unknown);
                background = ContextCompat.getColor(this, R.color.neutral_container);
                foreground = ContextCompat.getColor(this, R.color.on_surface_variant);
                break;
        }

        if (inactive && showTemperature) {
            label = getString(R.string.condition_last_data, label);
        }

        conditionText.setText(label);
        tintChip(conditionChip, conditionDot, conditionText, background, foreground);

        String deviceCondition = model.getKondisi();
        if (deviceCondition != null && !deviceCondition.trim().isEmpty() && !sensorError) {
            conditionSource.setText(getString(R.string.condition_source, deviceCondition));
            conditionSource.setVisibility(View.VISIBLE);
        } else {
            conditionSource.setVisibility(View.GONE);
        }
    }

    private void renderHumidity(Dht11Model model, boolean sensorError) {
        if (!model.hasKelembapan() || sensorError) {
            humidityValue.setText(R.string.humidity_empty);
            return;
        }
        humidityValue.setText(String.format(Locale.US, "%s %%",
                formatNumber(model.getKelembapan())));
    }

    private void renderLamp(ImageView icon, TextView status, @Nullable Boolean value) {
        int iconBackground;
        int iconTint;
        int statusBackground;
        int statusForeground;
        String label;

        if (value == null) {
            label = getString(R.string.lamp_unknown);
            iconBackground = ContextCompat.getColor(this, R.color.lamp_off_container);
            iconTint = ContextCompat.getColor(this, R.color.lamp_off);
            statusBackground = ContextCompat.getColor(this, R.color.neutral_container);
            statusForeground = ContextCompat.getColor(this, R.color.on_surface_variant);
        } else if (value) {
            label = getString(R.string.lamp_on);
            iconBackground = ContextCompat.getColor(this, R.color.lamp_on_container);
            iconTint = ContextCompat.getColor(this, R.color.lamp_on);
            statusBackground = ContextCompat.getColor(this, R.color.lamp_on_container);
            statusForeground = ContextCompat.getColor(this, R.color.lamp_on);
        } else {
            label = getString(R.string.lamp_off);
            iconBackground = ContextCompat.getColor(this, R.color.lamp_off_container);
            iconTint = ContextCompat.getColor(this, R.color.lamp_off);
            statusBackground = ContextCompat.getColor(this, R.color.neutral_container);
            statusForeground = ContextCompat.getColor(this, R.color.on_surface_variant);
        }

        status.setText(label);
        icon.setBackgroundTintList(ColorStateList.valueOf(iconBackground));
        icon.setImageTintList(ColorStateList.valueOf(iconTint));
        status.setBackgroundTintList(ColorStateList.valueOf(statusBackground));
        status.setTextColor(statusForeground);
    }

    private void renderSensorControl(Dht11Model model) {
        boolean configured = Boolean.TRUE.equals(viewModel.getFirebaseConfigured().getValue());
        boolean connected = Boolean.TRUE.equals(viewModel.getFirebaseConnected().getValue());
        boolean busy = Boolean.TRUE.equals(viewModel.getWriteInProgress().getValue());

        if (!model.hasSensorStatus()) {
            sensorStateTitle.setText(R.string.sensor_state_off);
            sensorStateDesc.setText(R.string.sensor_state_waiting);
            setSwitchChecked(false);
        } else if (model.isSensorEnabled()) {
            sensorStateTitle.setText(R.string.sensor_state_on);
            sensorStateDesc.setText(R.string.sensor_state_on_desc);
            setSwitchChecked(true);
        } else {
            sensorStateTitle.setText(R.string.sensor_state_off);
            sensorStateDesc.setText(R.string.sensor_state_off_desc);
            setSwitchChecked(false);
        }

        sensorSwitch.setEnabled(canToggle() && !busy);
        sensorSwitch.setContentDescription(sensorStateTitle.getText());
        if (!configured || !connected) {
            sensorStateDesc.setText(configured
                    ? R.string.last_update_firebase_offline
                    : R.string.config_error_title);
        }
    }

    private boolean canToggle() {
        boolean configured = Boolean.TRUE.equals(viewModel.getFirebaseConfigured().getValue());
        boolean connected = Boolean.TRUE.equals(viewModel.getFirebaseConnected().getValue());
        return configured && connected;
    }

    private void renderLastUpdate(@Nullable Dht11Model model) {
        if (model == null) {
            model = new Dht11Model();
        }

        boolean configured = Boolean.TRUE.equals(viewModel.getFirebaseConfigured().getValue());
        boolean connected = Boolean.TRUE.equals(viewModel.getFirebaseConnected().getValue());
        boolean sensorError = model.hasSensorError();
        boolean inactive = model.hasSensorStatus() && !model.isSensorEnabled();

        String formatted = DateTimeUtils.formatUnixSeconds(model.getPembaruanTerakhir());
        if (formatted == null) {
            lastUpdateValue.setText(R.string.last_update_empty);
        } else {
            lastUpdateValue.setText(formatted);
        }

        String relative = DateTimeUtils.formatRelative(model.getPembaruanTerakhir());
        if (!configured) {
            lastUpdateStatus.setText(R.string.config_error_title);
        } else if (!connected) {
            lastUpdateStatus.setText(R.string.last_update_firebase_offline);
        } else if (sensorError) {
            lastUpdateStatus.setText(R.string.last_update_stale_error);
        } else if (formatted == null) {
            lastUpdateStatus.setText(R.string.last_update_waiting);
        } else if (inactive) {
            lastUpdateStatus.setText(R.string.last_update_stale_inactive);
        } else if (model.isEspOffline()) {
            lastUpdateStatus.setText(relative == null
                    ? getString(R.string.status_offline)
                    : getString(R.string.last_update_stale_offline, relative));
        } else if (relative == null) {
            lastUpdateStatus.setText(R.string.last_update_fresh);
        } else {
            lastUpdateStatus.setText(getString(R.string.last_update_relative, relative));
        }
    }

    // ================= HELPERS =================

    private void tintChip(View chip, View dot, TextView text, @ColorInt int background, @ColorInt int foreground) {
        chip.setBackgroundTintList(ColorStateList.valueOf(background));
        dot.setBackgroundTintList(ColorStateList.valueOf(foreground));
        text.setTextColor(foreground);
    }

    private String formatNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.05d) {
            return String.format(Locale.US, "%.0f", value);
        }
        return String.format(Locale.US, "%.1f", value);
    }

    private void showMessage(String message) {
        Snackbar.make(root, message, Snackbar.LENGTH_LONG).show();
    }
}
```

## app/src/main/java/com/projek/bdhtapp/model/Dht11Model.java

```java
package com.projek.bdhtapp.model;

/**
 * Model data dashboard DHT11.
 *
 * Seluruh nilai berasal dari Firebase Realtime Database, bukan dihitung di
 * aplikasi. Nilai nullable menandakan data belum tersedia di Firebase.
 */
public class Dht11Model {

    public static final int LEVEL_UNKNOWN = 0;
    public static final int LEVEL_NORMAL = 1;
    public static final int LEVEL_WARM = 2;
    public static final int LEVEL_HIGH = 3;

    public static final String KONEKSI_ONLINE = "online";
    public static final String KONEKSI_OFFLINE = "offline";

    private Double suhu;
    private Double kelembapan;
    private String kondisi;
    private Boolean lampu1;
    private Boolean lampu2;
    private String koneksi;
    private Long pembaruanTerakhir;
    private Boolean sensorError;
    private Boolean sensorAktif;
    private boolean dataReceived;

    public Dht11Model() {
    }

    public Dht11Model(Dht11Model other) {
        this.suhu = other.suhu;
        this.kelembapan = other.kelembapan;
        this.kondisi = other.kondisi;
        this.lampu1 = other.lampu1;
        this.lampu2 = other.lampu2;
        this.koneksi = other.koneksi;
        this.pembaruanTerakhir = other.pembaruanTerakhir;
        this.sensorError = other.sensorError;
        this.sensorAktif = other.sensorAktif;
        this.dataReceived = other.dataReceived;
    }

    public Dht11Model copy() {
        return new Dht11Model(this);
    }

    public Double getSuhu() {
        return suhu;
    }

    public void setSuhu(Double suhu) {
        this.suhu = suhu;
    }

    public Double getKelembapan() {
        return kelembapan;
    }

    public void setKelembapan(Double kelembapan) {
        this.kelembapan = kelembapan;
    }

    public String getKondisi() {
        return kondisi;
    }

    public void setKondisi(String kondisi) {
        this.kondisi = kondisi;
    }

    public Boolean getLampu1() {
        return lampu1;
    }

    public void setLampu1(Boolean lampu1) {
        this.lampu1 = lampu1;
    }

    public Boolean getLampu2() {
        return lampu2;
    }

    public void setLampu2(Boolean lampu2) {
        this.lampu2 = lampu2;
    }

    public String getKoneksi() {
        return koneksi;
    }

    public void setKoneksi(String koneksi) {
        this.koneksi = koneksi;
    }

    public Long getPembaruanTerakhir() {
        return pembaruanTerakhir;
    }

    public void setPembaruanTerakhir(Long pembaruanTerakhir) {
        this.pembaruanTerakhir = pembaruanTerakhir;
    }

    public Boolean getSensorError() {
        return sensorError;
    }

    public void setSensorError(Boolean sensorError) {
        this.sensorError = sensorError;
    }

    public Boolean getSensorAktif() {
        return sensorAktif;
    }

    public void setSensorAktif(Boolean sensorAktif) {
        this.sensorAktif = sensorAktif;
    }

    public boolean isDataReceived() {
        return dataReceived;
    }

    public void setDataReceived(boolean dataReceived) {
        this.dataReceived = dataReceived;
    }

    public boolean hasSuhu() {
        return suhu != null;
    }

    public boolean hasKelembapan() {
        return kelembapan != null;
    }

    public boolean hasLampu1() {
        return lampu1 != null;
    }

    public boolean hasLampu2() {
        return lampu2 != null;
    }

    public boolean hasSensorStatus() {
        return sensorAktif != null;
    }

    public boolean isSensorEnabled() {
        return Boolean.TRUE.equals(sensorAktif);
    }

    public boolean hasSensorError() {
        return Boolean.TRUE.equals(sensorError);
    }

    public boolean isEspOnline() {
        return KONEKSI_ONLINE.equalsIgnoreCase(koneksi);
    }

    public boolean isEspOffline() {
        return KONEKSI_OFFLINE.equalsIgnoreCase(koneksi);
    }

    public boolean hasPembaruanTerakhir() {
        return pembaruanTerakhir != null && pembaruanTerakhir > 0;
    }

    /**
     * Level suhu untuk warna gauge dan label kondisi.
     *  - Normal : suhu <= 30 C
     *  - Hangat : 30 < suhu <= 33 C
     *  - Tinggi : suhu > 33 C
     */
    public int getTemperatureLevel() {
        if (suhu == null) {
            return LEVEL_UNKNOWN;
        }
        if (suhu <= 30d) {
            return LEVEL_NORMAL;
        }
        if (suhu <= 33d) {
            return LEVEL_WARM;
        }
        return LEVEL_HIGH;
    }
}
```

## app/src/main/java/com/projek/bdhtapp/repository/Dht11Repository.java

```java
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
```

## app/src/main/java/com/projek/bdhtapp/viewmodel/Dht11ViewModel.java

```java
package com.projek.bdhtapp.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.projek.bdhtapp.model.Dht11Model;
import com.projek.bdhtapp.repository.Dht11Repository;
import com.projek.bdhtapp.utils.Event;

/**
 * Menjembatani repository Firebase dengan UI. Activity hanya mengamati LiveData
 * dan tidak pernah menyentuh Firebase secara langsung.
 */
public class Dht11ViewModel extends ViewModel {

    private final Dht11Repository repository = new Dht11Repository();
    private final MutableLiveData<Boolean> writeInProgress = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> writeResult = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> writeError = new MutableLiveData<>();

    public LiveData<Dht11Model> getDevice() {
        return repository.getDevice();
    }

    public LiveData<Boolean> getFirebaseConnected() {
        return repository.getFirebaseConnected();
    }

    public LiveData<Boolean> getFirebaseConfigured() {
        return repository.getFirebaseConfigured();
    }

    public LiveData<String> getReadError() {
        return repository.getReadError();
    }

    public LiveData<Boolean> getWriteInProgress() {
        return writeInProgress;
    }

    /**
     * true = penulisan pengaturan sensor berhasil, false = gagal.
     */
    public LiveData<Event<Boolean>> getWriteResult() {
        return writeResult;
    }

    public LiveData<Event<String>> getWriteError() {
        return writeError;
    }

    /**
     * Menulis status sensor ke Firebase. Switch tidak diubah permanen oleh
     * ViewModel; UI yang mengembalikan tampilan jika penulisan gagal.
     */
    public void setSensorActive(boolean active) {
        if (Boolean.TRUE.equals(writeInProgress.getValue())) {
            return;
        }
        if (!repository.isFirebaseAvailable()) {
            writeResult.setValue(new Event<>(false));
            writeError.setValue(new Event<>("Firebase belum dikonfigurasi atau tidak tersedia."));
            return;
        }

        writeInProgress.setValue(true);
        repository.setSensorActive(active, (success, message) -> {
            writeInProgress.setValue(false);
            writeResult.setValue(new Event<>(success));
            if (!success) {
                String detail = message == null || message.trim().isEmpty()
                        ? "Gagal mengubah pengaturan sensor. Periksa koneksi internet."
                        : "Gagal mengubah pengaturan sensor: " + message;
                writeError.setValue(new Event<>(detail));
            }
        });
    }

    @Override
    protected void onCleared() {
        repository.stop();
        super.onCleared();
    }
}
```

## app/src/main/java/com/projek/bdhtapp/ui/GaugeView.java

```java
package com.projek.bdhtapp.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.color.MaterialColors;
import com.projek.bdhtapp.R;

import java.util.Locale;

/**
 * Circular gauge / speedometer suhu 0-50 C yang digambar manual dengan Canvas.
 *
 * Warna busur mengikuti ambang suhu:
 *  - <= 30 C : normal
 *  - 30..33 C: peringatan
 *  - > 33 C  : tinggi
 *
 * Nilai dianimasikan dengan ValueAnimator setiap kali data Firebase berubah.
 */
public class GaugeView extends View {

    private static final float MAX_TEMPERATURE = 50f;
    private static final float START_ANGLE = 135f;
    private static final float SWEEP_ANGLE = 270f;
    private static final float WARM_THRESHOLD = 30f;
    private static final float HIGH_THRESHOLD = 33f;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private final float density;
    private final int colorNormal;
    private final int colorWarm;
    private final int colorHigh;
    private final int colorTrack;
    private final int colorTick;
    private final int colorText;
    private final int colorTextMuted;

    private float animatedValue;
    private boolean hasData;
    @Nullable
    private ValueAnimator animator;

    public GaugeView(Context context) {
        this(context, null);
    }

    public GaugeView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GaugeView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;
        colorNormal = ContextCompat.getColor(context, R.color.gauge_normal);
        colorWarm = ContextCompat.getColor(context, R.color.gauge_warm);
        colorHigh = ContextCompat.getColor(context, R.color.gauge_high);
        colorTrack = ContextCompat.getColor(context, R.color.gauge_track);
        colorTick = ContextCompat.getColor(context, R.color.gauge_tick);
        colorText = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, Color.WHITE);
        colorTextMuted = MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorOnSurfaceVariant, colorTick);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(colorTrack);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(colorNormal);

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setColor(colorTick);

        tickLabelPaint.setColor(colorTextMuted);
        tickLabelPaint.setTextAlign(Paint.Align.CENTER);
        tickLabelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        valuePaint.setColor(colorText);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        unitPaint.setColor(colorTextMuted);
        unitPaint.setTextAlign(Paint.Align.CENTER);
        unitPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        knobPaint.setStyle(Paint.Style.FILL);

        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        updateContentDescription();
    }

    /**
     * Mengatur suhu yang ditampilkan (dari Firebase), dengan animasi.
     */
    public void setTemperature(double celsius, boolean animate) {
        float target = (float) Math.max(0d, Math.min(MAX_TEMPERATURE, celsius));
        hasData = true;

        if (animator != null) {
            animator.cancel();
            animator = null;
        }

        if (!animate) {
            animatedValue = target;
            updateContentDescription();
            invalidate();
            return;
        }

        animator = ValueAnimator.ofFloat(animatedValue, target);
        animator.setDuration(700L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            animatedValue = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
        updateContentDescription();
    }

    /**
     * Tidak ada data valid: tampilkan "-- C".
     */
    public void clearTemperature() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        hasData = false;
        animatedValue = 0f;
        updateContentDescription();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);

        if (heightMode != MeasureSpec.EXACTLY) {
            height = (int) (width * 0.82f);
        }
        int minHeight = (int) (220 * density);
        setMeasuredDimension(width, Math.max(height, minHeight));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        float width = getWidth();
        float height = getHeight();
        float padding = dp(10f);
        float stroke = dp(16f);

        float radius = Math.min(
                (width / 2f) - padding - (stroke / 2f),
                ((height - (padding * 2f) - stroke) / 1.75f)
        );
        radius = Math.max(radius, dp(40f));

        float centerX = width / 2f;
        float centerY = padding + (stroke / 2f) + radius;

        arcRect.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius);

        trackPaint.setStrokeWidth(stroke);
        progressPaint.setStrokeWidth(stroke);
        tickPaint.setStrokeWidth(dp(2f));
        tickLabelPaint.setTextSize(dp(10f));
        valuePaint.setTextSize(radius * 0.46f);
        unitPaint.setTextSize(radius * 0.17f);

        // Busur latar.
        canvas.drawArc(arcRect, START_ANGLE, SWEEP_ANGLE, false, trackPaint);

        int progressColor = resolveColor(animatedValue);
        if (hasData) {
            float sweep = SWEEP_ANGLE * (animatedValue / MAX_TEMPERATURE);
            progressPaint.setColor(progressColor);
            canvas.drawArc(arcRect, START_ANGLE, sweep, false, progressPaint);

            double radians = Math.toRadians(START_ANGLE + sweep);
            float knobX = centerX + (float) (Math.cos(radians) * radius);
            float knobY = centerY + (float) (Math.sin(radians) * radius);
            knobPaint.setColor(progressColor);
            canvas.drawCircle(knobX, knobY, stroke * 0.46f, knobPaint);
            knobPaint.setColor(Color.WHITE);
            canvas.drawCircle(knobX, knobY, stroke * 0.18f, knobPaint);
        }

        // Skala dan label tiap 10 C, minor tiap 5 C.
        for (int value = 0; value <= (int) MAX_TEMPERATURE; value += 5) {
            boolean major = value % 10 == 0;
            float angle = START_ANGLE + (SWEEP_ANGLE * (value / MAX_TEMPERATURE));
            double radians = Math.toRadians(angle);

            float outerRadius = radius - (stroke / 2f) - dp(8f);
            float innerRadius = outerRadius - (major ? dp(11f) : dp(6f));

            float startX = centerX + (float) (Math.cos(radians) * outerRadius);
            float startY = centerY + (float) (Math.sin(radians) * outerRadius);
            float endX = centerX + (float) (Math.cos(radians) * innerRadius);
            float endY = centerY + (float) (Math.sin(radians) * innerRadius);

            tickPaint.setColor(major ? colorTextMuted : colorTick);
            canvas.drawLine(startX, startY, endX, endY, tickPaint);

            if (major) {
                float labelRadius = innerRadius - dp(16f);
                float labelX = centerX + (float) (Math.cos(radians) * labelRadius);
                float labelY = centerY + (float) (Math.sin(radians) * labelRadius);
                canvas.drawText(
                        String.valueOf(value),
                        labelX,
                        labelY + (tickLabelPaint.getTextSize() / 3f),
                        tickLabelPaint
                );
            }
        }

        // Nilai utama.
        float valueY = centerY + (valuePaint.getTextSize() * 0.28f);
        if (hasData) {
            valuePaint.setColor(colorText);
            canvas.drawText(formatValue(animatedValue), centerX, valueY, valuePaint);
            unitPaint.setColor(progressColor);
            canvas.drawText("°C", centerX, valueY + (radius * 0.24f), unitPaint);
        } else {
            valuePaint.setColor(colorTextMuted);
            canvas.drawText("--", centerX, valueY, valuePaint);
            unitPaint.setColor(colorTextMuted);
            canvas.drawText("°C", centerX, valueY + (radius * 0.24f), unitPaint);
        }
    }

    private int resolveColor(float value) {
        if (value > HIGH_THRESHOLD) {
            return colorHigh;
        }
        if (value > WARM_THRESHOLD) {
            return colorWarm;
        }
        return colorNormal;
    }

    private String formatValue(float value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private float dp(float value) {
        return value * density;
    }

    private void updateContentDescription() {
        if (hasData) {
            setContentDescription("Suhu " + formatValue(animatedValue) + " derajat Celsius");
        } else {
            setContentDescription("Suhu belum tersedia");
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
```

## app/src/main/java/com/projek/bdhtapp/utils/DateTimeUtils.java

```java
package com.projek.bdhtapp.utils;

import androidx.annotation.Nullable;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Utilitas format waktu. Firebase menyimpan pembaruan_terakhir sebagai Unix
 * timestamp dalam detik, sedangkan Android memakai milidetik.
 */
public final class DateTimeUtils {

    private static final Locale LOCALE_ID = Locale.forLanguageTag("id-ID");

    private DateTimeUtils() {
    }

    /**
     * Format tanggal dan jam lokal, contoh: "05 Des 2026, 21:56:54".
     *
     * @param unixSeconds timestamp detik dari Firebase
     * @return null jika timestamp tidak valid
     */
    @Nullable
    public static String formatUnixSeconds(@Nullable Long unixSeconds) {
        if (unixSeconds == null || unixSeconds <= 0L) {
            return null;
        }
        try {
            SimpleDateFormat formatter = new SimpleDateFormat("dd MMM yyyy, HH:mm:ss", LOCALE_ID);
            formatter.setTimeZone(TimeZone.getDefault());
            return formatter.format(new Date(TimeUnit.SECONDS.toMillis(unixSeconds)));
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * Format jam saja, contoh: "21:56".
     */
    @Nullable
    public static String formatTimeOnly(@Nullable Long unixSeconds) {
        if (unixSeconds == null || unixSeconds <= 0L) {
            return null;
        }
        try {
            SimpleDateFormat formatter = new SimpleDateFormat("HH:mm", LOCALE_ID);
            formatter.setTimeZone(TimeZone.getDefault());
            return formatter.format(new Date(TimeUnit.SECONDS.toMillis(unixSeconds)));
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * Jarak waktu relatif terhadap sekarang, contoh: "12 detik lalu".
     */
    @Nullable
    public static String formatRelative(@Nullable Long unixSeconds) {
        if (unixSeconds == null || unixSeconds <= 0L) {
            return null;
        }
        long millis = TimeUnit.SECONDS.toMillis(unixSeconds);
        long diff = System.currentTimeMillis() - millis;
        if (diff < 0L) {
            diff = 0L;
        }

        long seconds = TimeUnit.MILLISECONDS.toSeconds(diff);
        if (seconds < 5L) {
            return "baru saja";
        }
        if (seconds < 60L) {
            return seconds + " detik lalu";
        }
        long minutes = TimeUnit.SECONDS.toMinutes(seconds);
        if (minutes < 60L) {
            return minutes + " menit lalu";
        }
        long hours = TimeUnit.MINUTES.toHours(minutes);
        if (hours < 24L) {
            return hours + " jam lalu";
        }
        long days = TimeUnit.HOURS.toDays(hours);
        if (days < 30L) {
            return days + " hari lalu";
        }
        long months = days / 30L;
        if (months < 12L) {
            return months + " bulan lalu";
        }
        return (months / 12L) + " tahun lalu";
    }
}
```

## app/src/main/java/com/projek/bdhtapp/utils/Event.java

```java
package com.projek.bdhtapp.utils;

import androidx.annotation.Nullable;

/**
 * Wrapper event satu kali pakai untuk LiveData, agar Snackbar/dialog tidak
 * terpicu ulang saat activity dirotasi.
 */
public class Event<T> {

    private final T content;
    private boolean handled;

    public Event(T content) {
        this.content = content;
    }

    @Nullable
    public T getContentIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    public T peekContent() {
        return content;
    }
}
```

## app/src/main/java/com/projek/bdhtapp/Dht11Application.java

```java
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
```

## app/src/main/res/layout/activity_main.xml

```xml
<?xml version="1.0" encoding="utf-8"?>
<androidx.coordinatorlayout.widget.CoordinatorLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    xmlns:tools="http://schemas.android.com/tools"
    android:id="@+id/root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@color/background"
    tools:context=".ui.MainActivity">

    <androidx.core.widget.NestedScrollView
        android:id="@+id/scroll"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:clipToPadding="false"
        android:fillViewport="true">

        <LinearLayout
            android:id="@+id/content"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="vertical"
            android:paddingLeft="20dp"
            android:paddingTop="20dp"
            android:paddingRight="20dp"
            android:paddingBottom="32dp">

            <!-- ================= HEADER ================= -->
            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:gravity="center_vertical"
                android:orientation="horizontal">

                <ImageView
                    android:id="@+id/appIcon"
                    android:layout_width="48dp"
                    android:layout_height="48dp"
                    android:background="@drawable/bg_circle"
                    android:backgroundTint="?attr/colorPrimaryContainer"
                    android:contentDescription="@string/app_name"
                    android:padding="12dp"
                    android:src="@drawable/ic_thermostat"
                    app:tint="?attr/colorOnPrimaryContainer" />

                <LinearLayout
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_marginStart="12dp"
                    android:layout_marginEnd="8dp"
                    android:layout_weight="1"
                    android:orientation="vertical">

                    <TextView
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:text="@string/app_name"
                        android:textColor="?attr/colorOnBackground"
                        android:textSize="20sp"
                        android:textStyle="bold" />

                    <TextView
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="2dp"
                        android:text="@string/app_subtitle"
                        android:textColor="?attr/colorOnSurfaceVariant"
                        android:textSize="12sp" />
                </LinearLayout>

                <LinearLayout
                    android:id="@+id/connectionChip"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:background="@drawable/bg_chip"
                    android:gravity="center_vertical"
                    android:orientation="horizontal"
                    android:paddingLeft="10dp"
                    android:paddingTop="6dp"
                    android:paddingRight="12dp"
                    android:paddingBottom="6dp">

                    <View
                        android:id="@+id/connectionDot"
                        android:layout_width="8dp"
                        android:layout_height="8dp"
                        android:background="@drawable/bg_circle" />

                    <TextView
                        android:id="@+id/connectionText"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="6dp"
                        android:text="@string/status_unknown"
                        android:textColor="?attr/colorOnSurfaceVariant"
                        android:textSize="11sp"
                        android:textStyle="bold" />
                </LinearLayout>
            </LinearLayout>

            <com.google.android.material.progressindicator.LinearProgressIndicator
                android:id="@+id/loadingIndicator"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="18dp"
                android:indeterminate="true"
                app:indicatorColor="?attr/colorPrimary"
                app:trackColor="@color/surface_variant"
                app:trackCornerRadius="2dp"
                app:trackThickness="3dp" />

            <!-- Firebase belum dikonfigurasi -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/configErrorCard"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="18dp"
                android:visibility="gone"
                app:cardBackgroundColor="@color/danger_container"
                app:cardCornerRadius="20dp"
                app:cardElevation="0dp"
                app:strokeWidth="0dp"
                tools:visibility="visible">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="horizontal"
                    android:padding="16dp">

                    <ImageView
                        android:layout_width="22dp"
                        android:layout_height="22dp"
                        android:contentDescription="@null"
                        android:src="@drawable/ic_warning"
                        app:tint="@color/danger" />

                    <LinearLayout
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="12dp"
                        android:layout_weight="1"
                        android:orientation="vertical">

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="@string/config_error_title"
                            android:textColor="@color/danger"
                            android:textSize="13sp"
                            android:textStyle="bold" />

                        <TextView
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="4dp"
                            android:lineSpacingExtra="2dp"
                            android:text="@string/config_error_message"
                            android:textColor="@color/on_danger_container"
                            android:textSize="12sp" />
                    </LinearLayout>
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- Firebase terputus -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/firebaseBanner"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="18dp"
                android:visibility="gone"
                app:cardBackgroundColor="@color/surface_variant"
                app:cardCornerRadius="20dp"
                app:cardElevation="0dp"
                app:strokeWidth="0dp">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center_vertical"
                    android:orientation="horizontal"
                    android:padding="14dp">

                    <ImageView
                        android:layout_width="20dp"
                        android:layout_height="20dp"
                        android:contentDescription="@null"
                        android:src="@drawable/ic_cloud_off"
                        app:tint="?attr/colorOnSurfaceVariant" />

                    <LinearLayout
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="12dp"
                        android:layout_weight="1"
                        android:orientation="vertical">

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="@string/firebase_banner_title"
                            android:textColor="?attr/colorOnSurface"
                            android:textSize="13sp"
                            android:textStyle="bold" />

                        <TextView
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="2dp"
                            android:text="@string/firebase_banner_message"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="12sp" />
                    </LinearLayout>
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- Sensor error -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/sensorErrorCard"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="18dp"
                android:visibility="gone"
                app:cardBackgroundColor="@color/danger_container"
                app:cardCornerRadius="20dp"
                app:cardElevation="0dp"
                app:strokeWidth="0dp"
                tools:visibility="visible">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="horizontal"
                    android:padding="16dp">

                    <ImageView
                        android:layout_width="22dp"
                        android:layout_height="22dp"
                        android:contentDescription="@null"
                        android:src="@drawable/ic_warning"
                        app:tint="@color/danger" />

                    <LinearLayout
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="12dp"
                        android:layout_weight="1"
                        android:orientation="vertical">

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="@string/sensor_error_title"
                            android:textColor="@color/danger"
                            android:textSize="13sp"
                            android:textStyle="bold" />

                        <TextView
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="4dp"
                            android:lineSpacingExtra="2dp"
                            android:text="@string/sensor_error_message"
                            android:textColor="@color/on_danger_container"
                            android:textSize="12sp" />
                    </LinearLayout>
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- Monitoring nonaktif -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/sensorInactiveCard"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="18dp"
                android:visibility="gone"
                app:cardBackgroundColor="@color/warning_container"
                app:cardCornerRadius="20dp"
                app:cardElevation="0dp"
                app:strokeWidth="0dp"
                tools:visibility="visible">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center_vertical"
                    android:orientation="horizontal"
                    android:padding="14dp">

                    <ImageView
                        android:layout_width="20dp"
                        android:layout_height="20dp"
                        android:contentDescription="@null"
                        android:src="@drawable/ic_info"
                        app:tint="@color/warning" />

                    <TextView
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="12dp"
                        android:layout_weight="1"
                        android:lineSpacingExtra="2dp"
                        android:text="@string/sensor_inactive_message"
                        android:textColor="@color/on_warning_container"
                        android:textSize="12sp" />
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- ================= GAUGE ================= -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/gaugeCard"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="18dp"
                app:cardBackgroundColor="?attr/colorSurface"
                app:cardCornerRadius="28dp"
                app:cardElevation="0dp"
                app:strokeColor="@color/outline"
                app:strokeWidth="1dp">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="vertical"
                    android:paddingLeft="20dp"
                    android:paddingTop="18dp"
                    android:paddingRight="20dp"
                    android:paddingBottom="20dp">

                    <LinearLayout
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:gravity="center_vertical"
                        android:orientation="horizontal">

                        <TextView
                            android:layout_width="0dp"
                            android:layout_height="wrap_content"
                            android:layout_weight="1"
                            android:text="@string/air_temperature"
                            android:textColor="?attr/colorOnSurface"
                            android:textSize="14sp"
                            android:textStyle="bold" />

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="@string/gauge_scale"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="11sp" />
                    </LinearLayout>

                    <com.projek.bdhtapp.ui.GaugeView
                        android:id="@+id/gauge"
                        android:layout_width="match_parent"
                        android:layout_height="270dp"
                        android:layout_marginTop="4dp" />

                    <LinearLayout
                        android:id="@+id/conditionChip"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_gravity="center_horizontal"
                        android:background="@drawable/bg_chip"
                        android:gravity="center_vertical"
                        android:orientation="horizontal"
                        android:paddingLeft="12dp"
                        android:paddingTop="6dp"
                        android:paddingRight="14dp"
                        android:paddingBottom="6dp">

                        <View
                            android:id="@+id/conditionDot"
                            android:layout_width="8dp"
                            android:layout_height="8dp"
                            android:background="@drawable/bg_circle" />

                        <TextView
                            android:id="@+id/conditionText"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginStart="6dp"
                            android:text="@string/condition_unknown"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="12sp"
                            android:textStyle="bold" />
                    </LinearLayout>

                    <TextView
                        android:id="@+id/conditionSource"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_gravity="center_horizontal"
                        android:layout_marginTop="8dp"
                        android:textColor="?attr/colorOnSurfaceVariant"
                        android:textSize="11sp"
                        android:visibility="gone"
                        tools:text="Kondisi perangkat: Normal"
                        tools:visibility="visible" />
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- ================= HUMIDITY ================= -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/humidityCard"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="12dp"
                app:cardBackgroundColor="?attr/colorSurface"
                app:cardCornerRadius="24dp"
                app:cardElevation="0dp"
                app:strokeColor="@color/outline"
                app:strokeWidth="1dp">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center_vertical"
                    android:orientation="horizontal"
                    android:padding="18dp">

                    <ImageView
                        android:layout_width="44dp"
                        android:layout_height="44dp"
                        android:background="@drawable/bg_circle"
                        android:backgroundTint="?attr/colorPrimaryContainer"
                        android:contentDescription="@null"
                        android:padding="11dp"
                        android:src="@drawable/ic_humidity"
                        app:tint="?attr/colorOnPrimaryContainer" />

                    <LinearLayout
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="14dp"
                        android:layout_weight="1"
                        android:orientation="vertical">

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="@string/air_humidity"
                            android:textColor="?attr/colorOnSurface"
                            android:textSize="14sp"
                            android:textStyle="bold" />

                        <TextView
                            android:id="@+id/humidityHint"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="2dp"
                            android:text="@string/humidity_hint"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="11sp" />
                    </LinearLayout>

                    <TextView
                        android:id="@+id/humidityValue"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:fontFamily="sans-serif-light"
                        android:text="@string/value_empty"
                        android:textColor="?attr/colorOnSurface"
                        android:textSize="30sp"
                        tools:text="70 %" />
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- ================= LAMP CARDS ================= -->
            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="12dp"
                android:baselineAligned="false"
                android:orientation="horizontal">

                <com.google.android.material.card.MaterialCardView
                    android:id="@+id/lamp1Card"
                    android:layout_width="0dp"
                    android:layout_height="match_parent"
                    android:layout_weight="1"
                    app:cardBackgroundColor="?attr/colorSurface"
                    app:cardCornerRadius="24dp"
                    app:cardElevation="0dp"
                    app:strokeColor="@color/outline"
                    app:strokeWidth="1dp">

                    <LinearLayout
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:orientation="vertical"
                        android:padding="16dp">

                        <LinearLayout
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:gravity="center_vertical"
                            android:orientation="horizontal">

                            <ImageView
                                android:id="@+id/lamp1Icon"
                                android:layout_width="38dp"
                                android:layout_height="38dp"
                                android:background="@drawable/bg_circle"
                                android:backgroundTint="@color/lamp_off_container"
                                android:contentDescription="@null"
                                android:padding="9dp"
                                android:src="@drawable/ic_lightbulb"
                                app:tint="@color/lamp_off" />

                            <Space
                                android:layout_width="0dp"
                                android:layout_height="1dp"
                                android:layout_weight="1" />

                            <TextView
                                android:id="@+id/lamp1Status"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:background="@drawable/bg_chip"
                                android:paddingLeft="10dp"
                                android:paddingTop="4dp"
                                android:paddingRight="10dp"
                                android:paddingBottom="4dp"
                                android:text="@string/lamp_unknown"
                                android:textColor="?attr/colorOnSurfaceVariant"
                                android:textSize="10sp"
                                android:textStyle="bold" />
                        </LinearLayout>

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="12dp"
                            android:text="@string/lamp_1"
                            android:textColor="?attr/colorOnSurface"
                            android:textSize="14sp"
                            android:textStyle="bold" />

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="2dp"
                            android:text="@string/gpio4"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="11sp" />
                    </LinearLayout>
                </com.google.android.material.card.MaterialCardView>

                <com.google.android.material.card.MaterialCardView
                    android:id="@+id/lamp2Card"
                    android:layout_width="0dp"
                    android:layout_height="match_parent"
                    android:layout_marginStart="12dp"
                    android:layout_weight="1"
                    app:cardBackgroundColor="?attr/colorSurface"
                    app:cardCornerRadius="24dp"
                    app:cardElevation="0dp"
                    app:strokeColor="@color/outline"
                    app:strokeWidth="1dp">

                    <LinearLayout
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:orientation="vertical"
                        android:padding="16dp">

                        <LinearLayout
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:gravity="center_vertical"
                            android:orientation="horizontal">

                            <ImageView
                                android:id="@+id/lamp2Icon"
                                android:layout_width="38dp"
                                android:layout_height="38dp"
                                android:background="@drawable/bg_circle"
                                android:backgroundTint="@color/lamp_off_container"
                                android:contentDescription="@null"
                                android:padding="9dp"
                                android:src="@drawable/ic_lightbulb"
                                app:tint="@color/lamp_off" />

                            <Space
                                android:layout_width="0dp"
                                android:layout_height="1dp"
                                android:layout_weight="1" />

                            <TextView
                                android:id="@+id/lamp2Status"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:background="@drawable/bg_chip"
                                android:paddingLeft="10dp"
                                android:paddingTop="4dp"
                                android:paddingRight="10dp"
                                android:paddingBottom="4dp"
                                android:text="@string/lamp_unknown"
                                android:textColor="?attr/colorOnSurfaceVariant"
                                android:textSize="10sp"
                                android:textStyle="bold" />
                        </LinearLayout>

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="12dp"
                            android:text="@string/lamp_2"
                            android:textColor="?attr/colorOnSurface"
                            android:textSize="14sp"
                            android:textStyle="bold" />

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="2dp"
                            android:text="@string/gpio5"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="11sp" />
                    </LinearLayout>
                </com.google.android.material.card.MaterialCardView>
            </LinearLayout>

            <!-- ================= SENSOR CONTROL ================= -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/controlCard"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="12dp"
                app:cardBackgroundColor="?attr/colorSurface"
                app:cardCornerRadius="24dp"
                app:cardElevation="0dp"
                app:strokeColor="@color/outline"
                app:strokeWidth="1dp">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="vertical"
                    android:padding="18dp">

                    <LinearLayout
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:gravity="center_vertical"
                        android:orientation="horizontal">

                        <ImageView
                            android:layout_width="20dp"
                            android:layout_height="20dp"
                            android:contentDescription="@null"
                            android:src="@drawable/ic_settings_remote"
                            app:tint="?attr/colorOnSurfaceVariant" />

                        <TextView
                            android:layout_width="0dp"
                            android:layout_height="wrap_content"
                            android:layout_marginStart="10dp"
                            android:layout_weight="1"
                            android:text="@string/sensor_control_title"
                            android:textColor="?attr/colorOnSurface"
                            android:textSize="14sp"
                            android:textStyle="bold" />
                    </LinearLayout>

                    <TextView
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="6dp"
                        android:lineSpacingExtra="2dp"
                        android:text="@string/sensor_control_description"
                        android:textColor="?attr/colorOnSurfaceVariant"
                        android:textSize="12sp" />

                    <LinearLayout
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="16dp"
                        android:gravity="center_vertical"
                        android:orientation="horizontal">

                        <LinearLayout
                            android:layout_width="0dp"
                            android:layout_height="wrap_content"
                            android:layout_weight="1"
                            android:orientation="vertical">

                            <TextView
                                android:id="@+id/sensorStateTitle"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:text="@string/sensor_state_off"
                                android:textColor="?attr/colorOnSurface"
                                android:textSize="14sp"
                                android:textStyle="bold" />

                            <TextView
                                android:id="@+id/sensorStateDesc"
                                android:layout_width="match_parent"
                                android:layout_height="wrap_content"
                                android:layout_marginTop="2dp"
                                android:text="@string/sensor_state_waiting"
                                android:textColor="?attr/colorOnSurfaceVariant"
                                android:textSize="11sp" />
                        </LinearLayout>

                        <com.google.android.material.materialswitch.MaterialSwitch
                            android:id="@+id/sensorSwitch"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginStart="12dp"
                            android:contentDescription="@string/sensor_control_title" />
                    </LinearLayout>
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- ================= LAST UPDATE ================= -->
            <com.google.android.material.card.MaterialCardView
                android:id="@+id/updateCard"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="12dp"
                app:cardBackgroundColor="?attr/colorSurface"
                app:cardCornerRadius="24dp"
                app:cardElevation="0dp"
                app:strokeColor="@color/outline"
                app:strokeWidth="1dp">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center_vertical"
                    android:orientation="horizontal"
                    android:padding="18dp">

                    <ImageView
                        android:layout_width="38dp"
                        android:layout_height="38dp"
                        android:background="@drawable/bg_circle"
                        android:backgroundTint="@color/surface_variant"
                        android:contentDescription="@null"
                        android:padding="9dp"
                        android:src="@drawable/ic_schedule"
                        app:tint="?attr/colorOnSurfaceVariant" />

                    <LinearLayout
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="14dp"
                        android:layout_weight="1"
                        android:orientation="vertical">

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="@string/last_update_title"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="11sp" />

                        <TextView
                            android:id="@+id/lastUpdateValue"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="2dp"
                            android:text="@string/last_update_empty"
                            android:textColor="?attr/colorOnSurface"
                            android:textSize="14sp"
                            android:textStyle="bold"
                            tools:text="05 Des 2026, 21:56:54" />

                        <TextView
                            android:id="@+id/lastUpdateStatus"
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="2dp"
                            android:text="@string/last_update_waiting"
                            android:textColor="?attr/colorOnSurfaceVariant"
                            android:textSize="11sp"
                            tools:text="Data terbaru • 12 detik lalu" />
                    </LinearLayout>
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <TextView
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="20dp"
                android:gravity="center"
                android:text="@string/footer_source"
                android:textColor="?attr/colorOnSurfaceVariant"
                android:textSize="11sp" />
        </LinearLayout>
    </androidx.core.widget.NestedScrollView>
</androidx.coordinatorlayout.widget.CoordinatorLayout>
```

## app/src/main/res/values/colors.xml

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="white">#FFFFFFFF</color>
    <color name="black">#FF000000</color>

    <!-- Brand & surface (light) -->
    <color name="primary">#0F766E</color>
    <color name="on_primary">#FFFFFFFF</color>
    <color name="primary_container">#C6EFE8</color>
    <color name="on_primary_container">#00201C</color>
    <color name="secondary">#4A635F</color>
    <color name="on_secondary">#FFFFFFFF</color>

    <color name="background">#F4F8F7</color>
    <color name="surface">#FFFFFFFF</color>
    <color name="surface_variant">#E3EDEA</color>
    <color name="on_surface">#111C1A</color>
    <color name="on_background">#111C1A</color>
    <color name="on_surface_variant">#5B6B68</color>
    <color name="outline">#C6D5D1</color>

    <!-- Semantic -->
    <color name="success">#177245</color>
    <color name="success_container">#C9F2DA</color>
    <color name="warning">#A35B00</color>
    <color name="on_warning_container">#3D2600</color>
    <color name="warning_container">#FFE7BF</color>
    <color name="danger">#BA1A1A</color>
    <color name="on_danger_container">#410002</color>
    <color name="danger_container">#FFDAD6</color>
    <color name="neutral_container">#E3EDEA</color>

    <!-- Gauge -->
    <color name="gauge_normal">#0E8A72</color>
    <color name="gauge_warm">#D97706</color>
    <color name="gauge_high">#DC2626</color>
    <color name="gauge_track">#E2EDEA</color>
    <color name="gauge_tick">#93A5A1</color>

    <!-- Lamp indicator -->
    <color name="lamp_on">#B45309</color>
    <color name="lamp_on_container">#FFE9C7</color>
    <color name="lamp_off">#64746F</color>
    <color name="lamp_off_container">#E8F0EE</color>
</resources>
```

## app/src/main/res/values-night/colors.xml

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="background">#0B1413</color>
    <color name="surface">#131F1D</color>
    <color name="surface_variant">#1E2B29</color>
    <color name="on_surface">#E3F0ED</color>
    <color name="on_background">#E3F0ED</color>
    <color name="on_surface_variant">#A6B8B4</color>
    <color name="outline">#33423F</color>

    <color name="primary">#5CD6C4</color>
    <color name="on_primary">#003731</color>
    <color name="primary_container">#0C5148</color>
    <color name="on_primary_container">#B7F2E8</color>
    <color name="secondary">#B0CCC6</color>
    <color name="on_secondary">#1B3531</color>

    <color name="success">#6FDCA0</color>
    <color name="success_container">#10341F</color>
    <color name="warning">#FFC46B</color>
    <color name="on_warning_container">#FFE7BF</color>
    <color name="warning_container">#3A2A08</color>
    <color name="danger">#FFB4AB</color>
    <color name="on_danger_container">#FFDAD6</color>
    <color name="danger_container">#3B0A08</color>
    <color name="neutral_container">#1E2B29</color>

    <color name="gauge_normal">#4FD8BE</color>
    <color name="gauge_warm">#FFB74D</color>
    <color name="gauge_high">#FF8A80</color>
    <color name="gauge_track">#1F2D2A</color>
    <color name="gauge_tick">#7F918D</color>

    <color name="lamp_on">#FFC24D</color>
    <color name="lamp_on_container">#3A2A08</color>
    <color name="lamp_off">#8B9C98</color>
    <color name="lamp_off_container">#1B2826</color>
</resources>
```

## app/src/main/res/values/themes.xml

```xml
<resources xmlns:tools="http://schemas.android.com/tools">
    <!-- Tema terang Material Design 3 -->
    <style name="Base.Theme.BDhtApp" parent="Theme.Material3.DayNight.NoActionBar">
        <item name="colorPrimary">@color/primary</item>
        <item name="colorOnPrimary">@color/on_primary</item>
        <item name="colorPrimaryContainer">@color/primary_container</item>
        <item name="colorOnPrimaryContainer">@color/on_primary_container</item>
        <item name="colorSecondary">@color/secondary</item>
        <item name="colorOnSecondary">@color/on_secondary</item>

        <item name="android:colorBackground">@color/background</item>
        <item name="colorOnBackground">@color/on_background</item>
        <item name="colorSurface">@color/surface</item>
        <item name="colorOnSurface">@color/on_surface</item>
        <item name="colorSurfaceVariant">@color/surface_variant</item>
        <item name="colorOnSurfaceVariant">@color/on_surface_variant</item>
        <item name="colorOutline">@color/outline</item>

        <item name="colorError">@color/danger</item>
        <item name="colorOnError">@color/white</item>
        <item name="colorErrorContainer">@color/danger_container</item>
        <item name="colorOnErrorContainer">@color/on_danger_container</item>

        <item name="android:windowBackground">@color/background</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@color/background</item>
        <item name="android:windowLightStatusBar">true</item>
        <item name="android:windowLightNavigationBar" tools:targetApi="27">true</item>
        <item name="android:fontFamily">sans-serif</item>
    </style>

    <style name="Theme.BDhtApp" parent="Base.Theme.BDhtApp" />
</resources>
```

## app/src/main/res/values-night/themes.xml

```xml
<resources xmlns:tools="http://schemas.android.com/tools">
    <!-- Tema gelap Material Design 3 -->
    <style name="Base.Theme.BDhtApp" parent="Theme.Material3.DayNight.NoActionBar">
        <item name="colorPrimary">@color/primary</item>
        <item name="colorOnPrimary">@color/on_primary</item>
        <item name="colorPrimaryContainer">@color/primary_container</item>
        <item name="colorOnPrimaryContainer">@color/on_primary_container</item>
        <item name="colorSecondary">@color/secondary</item>
        <item name="colorOnSecondary">@color/on_secondary</item>

        <item name="android:colorBackground">@color/background</item>
        <item name="colorOnBackground">@color/on_background</item>
        <item name="colorSurface">@color/surface</item>
        <item name="colorOnSurface">@color/on_surface</item>
        <item name="colorSurfaceVariant">@color/surface_variant</item>
        <item name="colorOnSurfaceVariant">@color/on_surface_variant</item>
        <item name="colorOutline">@color/outline</item>

        <item name="colorError">@color/danger</item>
        <item name="colorOnError">@color/on_danger_container</item>
        <item name="colorErrorContainer">@color/danger_container</item>
        <item name="colorOnErrorContainer">@color/on_danger_container</item>

        <item name="android:windowBackground">@color/background</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@color/background</item>
        <item name="android:windowLightStatusBar">false</item>
        <item name="android:windowLightNavigationBar" tools:targetApi="27">false</item>
        <item name="android:fontFamily">sans-serif</item>
    </style>
</resources>
```

## app/src/main/res/values/strings.xml

```xml
<resources>
    <string name="app_name">DHT11 Monitoring</string>
    <string name="app_subtitle">Monitoring Suhu &amp; Kelembapan</string>

    <string name="status_online">Online</string>
    <string name="status_offline">Offline</string>
    <string name="status_unknown">Unknown</string>

    <string name="air_temperature">Suhu Udara</string>
    <string name="air_humidity">Kelembapan Udara</string>
    <string name="humidity_hint">Relative humidity</string>
    <string name="gauge_scale">0 – 50 °C</string>
    <string name="value_empty">--</string>
    <string name="humidity_empty">-- %</string>

    <string name="condition_normal">Normal</string>
    <string name="condition_warm">Hangat</string>
    <string name="condition_high">Tinggi</string>
    <string name="condition_unknown">Belum ada data</string>
    <string name="condition_source">Kondisi perangkat: %1$s</string>
    <string name="condition_last_data">%1$s · data terakhir</string>

    <string name="lamp_1">Lampu 1</string>
    <string name="lamp_2">Lampu 2</string>
    <string name="gpio4">GPIO4</string>
    <string name="gpio5">GPIO5</string>
    <string name="lamp_on">ON</string>
    <string name="lamp_off">OFF</string>
    <string name="lamp_unknown">—</string>
    <string name="lamp_status_on">Lampu menyala</string>
    <string name="lamp_status_off">Lampu mati</string>
    <string name="lamp_status_unknown">Status belum tersedia</string>

    <string name="sensor_control_title">Kontrol Sensor</string>
    <string name="sensor_control_description">Sensor dikendalikan dari aplikasi. Saat dinonaktifkan, ESP8266 berhenti membaca DHT11 dan mematikan kedua lampu indikator.</string>
    <string name="sensor_state_on">Sensor Aktif</string>
    <string name="sensor_state_off">Sensor Nonaktif</string>
    <string name="sensor_state_waiting">Menunggu data pengaturan dari Firebase</string>
    <string name="sensor_state_on_desc">Pembacaan suhu dan kelembapan berjalan.</string>
    <string name="sensor_state_off_desc">Pembacaan sensor dihentikan. Data terakhir tetap ditampilkan.</string>
    <string name="sensor_disable_dialog_title">Nonaktifkan sensor?</string>
    <string name="sensor_disable_dialog_message">ESP8266 akan berhenti membaca DHT11 dan mematikan kedua lampu indikator. Nilai suhu dan kelembapan terakhir tetap tersimpan.</string>
    <string name="sensor_disable_confirm">Nonaktifkan</string>
    <string name="sensor_disable_cancel">Batal</string>
    <string name="sensor_write_success">Pengaturan sensor diperbarui.</string>
    <string name="sensor_write_in_progress">Mengirim pengaturan ke Firebase…</string>

    <string name="last_update_title">Pembaruan Terakhir</string>
    <string name="last_update_empty">Belum ada data</string>
    <string name="last_update_waiting">Menunggu data dari perangkat</string>
    <string name="last_update_fresh">Data terbaru</string>
    <string name="last_update_relative">Data terbaru • %1$s</string>
    <string name="last_update_stale_offline">Perangkat offline • %1$s</string>
    <string name="last_update_stale_inactive">Data terakhir • monitoring nonaktif</string>
    <string name="last_update_stale_error">Pembaruan terhenti karena sensor error</string>
    <string name="last_update_firebase_offline">Menunggu koneksi Firebase</string>

    <string name="sensor_error_title">Sensor DHT11 bermasalah</string>
    <string name="sensor_error_message">Sensor gagal membaca suhu dan kelembapan. Nilai terakhir tidak ditampilkan agar tidak dianggap data baru. Periksa kabel dan catu daya sensor pada ESP8266.</string>

    <string name="sensor_inactive_message">Monitoring sedang dinonaktifkan. Suhu dan kelembapan di bawah adalah data terakhir sebelum sensor dimatikan.</string>

    <string name="firebase_banner_title">Firebase belum terhubung</string>
    <string name="firebase_banner_message">Aplikasi menunggu koneksi ke Realtime Database. Data mungkin belum terbaru.</string>

    <string name="config_error_title">Firebase belum dikonfigurasi</string>
    <string name="config_error_message">Isi FIREBASE_API_KEY, FIREBASE_APP_ID, dan FIREBASE_PROJECT_ID di local.properties, lalu build ulang aplikasi. Lihat FIREBASE_SETUP.md.</string>

    <string name="footer_source">Sumber data: Firebase Realtime Database · dht11/device_001</string>
</resources>
```

## app/src/main/AndroidManifest.xml

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

    <application
        android:name=".Dht11Application"
        android:allowBackup="true"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:fullBackupContent="@xml/backup_rules"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.BDhtApp"
        tools:targetApi="31">
        <activity
            android:name=".ui.MainActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />

                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>

</manifest>
```

## app/build.gradle

```groovy
plugins {
    alias(libs.plugins.android.application)
}

// Firebase dibaca dari local.properties (tidak di-commit) atau gradle.properties.
// Tidak ada API key / kredensial yang ditulis di source code.
def localProperties = new Properties()
def localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.withInputStream { localProperties.load(it) }
}

def firebaseValue = { String key, String fallback ->
    def value = localProperties.getProperty(key)
    if (value == null || value.trim().isEmpty()) {
        value = project.findProperty(key)
    }
    if (value == null || value.toString().trim().isEmpty()) {
        value = fallback
    }
    return value.toString().replace("\\", "\\\\").replace("\"", "\\\"")
}

android {
    namespace 'com.projek.bdhtapp'
    compileSdk 36

    defaultConfig {
        applicationId "com.projek.bdhtapp"
        minSdk 24
        targetSdk 36
        versionCode 1
        versionName "1.0"

        testInstrumentationRunner "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField "String", "FIREBASE_API_KEY",
                "\"${firebaseValue('FIREBASE_API_KEY', '')}\""
        buildConfigField "String", "FIREBASE_APP_ID",
                "\"${firebaseValue('FIREBASE_APP_ID', '')}\""
        buildConfigField "String", "FIREBASE_PROJECT_ID",
                "\"${firebaseValue('FIREBASE_PROJECT_ID', '')}\""
        buildConfigField "String", "FIREBASE_DATABASE_URL",
                "\"${firebaseValue('FIREBASE_DATABASE_URL', 'https://projectiotbr-default-rtdb.asia-southeast1.firebasedatabase.app/')}\""
    }

    buildFeatures {
        buildConfig true
    }

    buildTypes {
        release {
            minifyEnabled false
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
        }
    }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_11
        targetCompatibility JavaVersion.VERSION_11
    }
}

dependencies {

    implementation libs.appcompat
    implementation libs.material
    implementation libs.activity
    implementation libs.constraintlayout

    implementation platform(libs.firebase.bom)
    implementation libs.firebase.database

    implementation libs.lifecycle.viewmodel
    implementation libs.lifecycle.livedata

    testImplementation libs.junit
    androidTestImplementation libs.ext.junit
    androidTestImplementation libs.espresso.core
}
```

## gradle/libs.versions.toml

```toml
[versions]
agp = "8.10.0"
junit = "4.13.2"
junitVersion = "1.3.0"
espressoCore = "3.7.0"
appcompat = "1.8.0"
material = "1.14.0"
activity = "1.13.0"
constraintlayout = "2.2.2"
firebaseBom = "33.7.0"
lifecycle = "2.8.7"

[libraries]
junit = { group = "junit", name = "junit", version.ref = "junit" }
ext-junit = { group = "androidx.test.ext", name = "junit", version.ref = "junitVersion" }
espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }
appcompat = { group = "androidx.appcompat", name = "appcompat", version.ref = "appcompat" }
material = { group = "com.google.android.material", name = "material", version.ref = "material" }
activity = { group = "androidx.activity", name = "activity", version.ref = "activity" }
constraintlayout = { group = "androidx.constraintlayout", name = "constraintlayout", version.ref = "constraintlayout" }
firebase-bom = { group = "com.google.firebase", name = "firebase-bom", version.ref = "firebaseBom" }
firebase-database = { group = "com.google.firebase", name = "firebase-database" }
lifecycle-viewmodel = { group = "androidx.lifecycle", name = "lifecycle-viewmodel", version.ref = "lifecycle" }
lifecycle-livedata = { group = "androidx.lifecycle", name = "lifecycle-livedata", version.ref = "lifecycle" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
```

## settings.gradle

```groovy
pluginManagement {
    repositories {
        // Mirror Maven Central lewat Google. Di jaringan ini repo.maven.apache.org
        // membalas 403, jadi mirror harus dicoba lebih dulu.
        maven {
            name = "googleMavenCentralMirror"
            url = "https://maven-central.storage-download.googleapis.com/maven2/"
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven {
            name = "googleMavenCentralMirror"
            url = "https://maven-central.storage-download.googleapis.com/maven2/"
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "BDhtApp"
include ':app'
```

