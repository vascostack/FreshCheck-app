package com.vasco.freshcheck.model;

public class RiwayatScan {
    private int idScan;
    private int idInfo;
    private String pathFoto;
    private float akurasi;
    private String sumber;
    private String tanggalScan;

    public RiwayatScan(int idInfo, String pathFoto, float akurasi,
                       String sumber, String tanggalScan) {
        this.idInfo = idInfo;
        this.pathFoto = pathFoto;
        this.akurasi = akurasi;
        this.sumber = sumber;
        this.tanggalScan = tanggalScan;
    }

    public int getIdScan() { return idScan; }
    public void setIdScan(int idScan) { this.idScan = idScan; }

    public int getIdInfo() { return idInfo; }
    public void setIdInfo(int idInfo) { this.idInfo = idInfo; }

    public String getPathFoto() { return pathFoto; }
    public void setPathFoto(String pathFoto) { this.pathFoto = pathFoto; }

    public float getAkurasi() { return akurasi; }
    public void setAkurasi(float akurasi) { this.akurasi = akurasi; }

    public String getSumber() { return sumber; }
    public void setSumber(String sumber) { this.sumber = sumber; }

    public String getTanggalScan() { return tanggalScan; }
    public void setTanggalScan(String tanggalScan) { this.tanggalScan = tanggalScan; }
}