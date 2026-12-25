# Konfigurasi Firebase — DHT11 Monitoring

Aplikasi ini **tidak** memakai plugin `google-services` dan **tidak** menyimpan
`google-services.json`. Firebase diinisialisasi manual di
`Dht11Application.java` memakai nilai dari `BuildConfig`. Tujuannya agar tidak
ada kredensial developer yang ter-commit dan aplikasi tetap bisa di-build.

## 0. Daftarkan aplikasi di Firebase project yang sama

Project: `projectiotbr` (sama dengan aplikasi Soil Moisture). Database URL tidak
berubah.

1. Firebase Console → Project settings → Your apps → **Add app** → Android.
2. Package name: `com.projek.bdhtapp` (harus sama dengan `applicationId` di
   `app/build.gradle`).
3. Download `google-services.json` bila ingin alur standar. File itu **tidak
   wajib** untuk proyek ini; kredensial bisa diisi manual seperti di bawah.
4. Jangan membuat project Firebase baru dan jangan mengubah rules Soil
   Moisture. Tambahkan hanya node `/dht11`.

## 1. Tambahkan kredensial di `local.properties`

Buka `local.properties` di root project (file ini tidak masuk version control),
lalu tambahkan baris berikut dan isi dengan milik Firebase project Anda
(Firebase Console → Project settings → Your apps → Android app):

```properties
FIREBASE_API_KEY=AIza...
FIREBASE_APP_ID=1:1234567890:android:abcdef123456
FIREBASE_PROJECT_ID=projectiotbr
# Opsional, default sudah ke database project ini:
FIREBASE_DATABASE_URL=https://projectiotbr-default-rtdb.asia-southeast1.firebasedatabase.app/
```

Nilai yang dibutuhkan:

| Key | Lokasi di Firebase Console |
| --- | --- |
| `FIREBASE_API_KEY` | Project settings → General → Web API Key |
| `FIREBASE_APP_ID` | Project settings → Your apps → App ID (`mobilesdk_app_id` di google-services.json) |
| `FIREBASE_PROJECT_ID` | Project settings → General → Project ID |

`FIREBASE_API_KEY` bukan database secret. Jangan pernah memakai
`databaseSecret` / legacy token di aplikasi Android.

## 2. Aturan Realtime Database

Minimal untuk pengujian (jangan dipakai di produksi):

```json
{
  "rules": {
    "dht11": {
      "device_001": {
        ".read": true,
        ".write": true
      }
    }
  }
}
```

Untuk produksi gunakan Firebase Authentication dan batasi rules ke user yang
berhak. Aplikasi ini tidak memakai Auth, jadi rules harus mengizinkan akses
anonim pada path `/dht11/device_001`.

## 3. Struktur data yang diharapkan

Database URL: `https://projectiotbr-default-rtdb.asia-southeast1.firebasedatabase.app/`

```json
{
  "dht11": {
    "device_001": {
      "pengaturan": { "sensor_aktif": true },
      "sensor": { "suhu": 29.5, "kelembapan": 70, "kondisi": "Normal" },
      "aktuator": { "lampu_1": false, "lampu_2": false },
      "status": {
        "koneksi": "online",
        "pembaruan_terakhir": 1796485014,
        "sensor_error": false
      }
    }
  }
}
```

`pembaruan_terakhir` adalah Unix timestamp **detik**.

## 4. Build

```bash
./gradlew assembleDebug
```

Jika kredensial belum diisi, aplikasi tetap bisa dibuka dan menampilkan pesan
"Firebase belum dikonfigurasi" — tidak crash.

Catatan: tanpa `google-services.json`, plugin tersebut tidak dipakai. Jika Anda
lebih suka alur standar Android Studio, konfigurasi manual di atas tetap aman;
cukup isi `local.properties`.
