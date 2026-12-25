# DHT11 Monitoring

Aplikasi Android (Java + XML + Material Design 3) untuk memantau suhu dan
kelembapan DHT11 melalui ESP8266 NodeMCU. Semua data dibaca dan ditulis lewat
Firebase Realtime Database; aplikasi tidak berkomunikasi langsung dengan
ESP8266.

## Fitur

- Dashboard real-time: suhu, kelembapan, status Lampu 1 (GPIO4) dan Lampu 2
  (GPIO5).
- Gauge suhu custom berbasis Canvas (skala 0–50 °C) dengan animasi dan warna
  Normal / Hangat / Tinggi.
- Indikator koneksi ESP8266 (Online / Offline / Unknown).
- Switch sensor dengan dialog konfirmasi saat menonaktifkan, plus rollback
  otomatis bila penulisan Firebase gagal.
- State loading, data kosong, Firebase terputus, ESP offline, sensor nonaktif,
  dan sensor error.

## Konfigurasi Firebase

Aplikasi memakai inisialisasi Firebase manual (tanpa `google-services.json`).
Isi kredensial di `local.properties` — lihat [FIREBASE_SETUP.md](FIREBASE_SETUP.md).

## Struktur

```
app/src/main/
├── AndroidManifest.xml
├── java/com/projek/bdhtapp/
│   ├── Dht11Application.java          inisialisasi Firebase manual
│   ├── model/Dht11Model.java          model + level suhu
│   ├── repository/Dht11Repository.java listener 9 path + setValue sensor_aktif
│   ├── viewmodel/Dht11ViewModel.java  LiveData, write state
│   ├── ui/MainActivity.java           render dashboard & dialog
│   ├── ui/GaugeView.java              gauge Canvas + animasi
│   └── utils/DateTimeUtils.java       format timestamp detik
└── res/
    ├── layout/activity_main.xml
    ├── drawable/                      ikon & background chip
    ├── values/                        warna, string, tema terang
    └── values-night/                  warna & tema gelap
```

## Build

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.
