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
