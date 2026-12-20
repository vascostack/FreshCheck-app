package com.vasco.freshcheck.model;
public class Kondisi {
    private int idKondisi;
    private String namaKondisi;
    public Kondisi(int idKondisi, String namaKondisi) {
        this.idKondisi = idKondisi;
        this.namaKondisi = namaKondisi;
    }
    public int getIdKondisi() { return idKondisi; }
    public void setIdKondisi(int idKondisi) { this.idKondisi = idKondisi; }

    public String getNamaKondisi() { return namaKondisi; }
    public void setNamaKondisi(String namaKondisi) { this.namaKondisi = namaKondisi; }

    @Override
    public String toString() {
        return namaKondisi;
    }
}