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
