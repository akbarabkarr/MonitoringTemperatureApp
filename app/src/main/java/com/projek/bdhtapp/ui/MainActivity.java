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
