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
