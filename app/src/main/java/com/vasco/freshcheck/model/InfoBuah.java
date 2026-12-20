package com.vasco.freshcheck.model;

public class InfoBuah {
    private int idInfo;
    private int idBuah;
    private int idKondisi;
    private String labelModel;
    private String saran;
    private String namaBuah;
    private String namaKondisi;

    public InfoBuah(int idInfo, int idBuah, int idKondisi, String labelModel,
                    String saran, String namaBuah, String namaKondisi) {
        this.idInfo = idInfo;
        this.idBuah = idBuah;
        this.idKondisi = idKondisi;
        this.labelModel = labelModel;
        this.saran = saran;
        this.namaBuah = namaBuah;
        this.namaKondisi = namaKondisi;
    }

    public int getIdInfo() { return idInfo; }
    public void setIdInfo(int idInfo) { this.idInfo = idInfo; }

    public int getIdBuah() { return idBuah; }
    public void setIdBuah(int idBuah) { this.idBuah = idBuah; }

    public int getIdKondisi() { return idKondisi; }
    public void setIdKondisi(int idKondisi) { this.idKondisi = idKondisi; }

    public String getLabelModel() { return labelModel; }
    public void setLabelModel(String labelModel) { this.labelModel = labelModel; }

    public String getSaran() { return saran; }
    public void setSaran(String saran) { this.saran = saran; }

    public String getNamaBuah() { return namaBuah; }
    public void setNamaBuah(String namaBuah) { this.namaBuah = namaBuah; }

    public String getNamaKondisi() { return namaKondisi; }
    public void setNamaKondisi(String namaKondisi) { this.namaKondisi = namaKondisi; }
}