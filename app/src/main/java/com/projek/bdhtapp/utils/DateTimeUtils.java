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
