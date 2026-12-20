package com.vasco.freshcheck.model;

public class RiwayatItem {
    private int idScan;
    private String pathFoto;
    private String namaBuah;
    private String namaKondisi;
    private float akurasi;
    private String sumber;
    private String tanggalScan;
    private String saran;

    public RiwayatItem(int idScan, String pathFoto, String namaBuah, String namaKondisi,
                       float akurasi, String sumber, String tanggalScan, String saran) {
        this.idScan = idScan;
        this.pathFoto = pathFoto;
        this.namaBuah = namaBuah;
        this.namaKondisi = namaKondisi;
        this.akurasi = akurasi;
        this.sumber = sumber;
        this.tanggalScan = tanggalScan;
        this.saran = saran;
    }

    public int getIdScan() { return idScan; }
    public String getPathFoto() { return pathFoto; }
    public String getNamaBuah() { return namaBuah; }
    public String getNamaKondisi() { return namaKondisi; }
    public float getAkurasi() { return akurasi; }
    public String getSumber() { return sumber; }
    public String getTanggalScan() { return tanggalScan; }
    public String getSaran() { return saran; }
}