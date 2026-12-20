package com.vasco.freshcheck.model;
public class Buah {
    private int idBuah;
    private String namaBuah;

    public Buah(int idBuah, String namaBuah) {
        this.idBuah = idBuah;
        this.namaBuah = namaBuah;
    }

    public int getIdBuah() { return idBuah; }
    public void setIdBuah(int idBuah) { this.idBuah = idBuah; }

    public String getNamaBuah() { return namaBuah; }
    public void setNamaBuah(String namaBuah) { this.namaBuah = namaBuah; }

    @Override
    public String toString() {
        return namaBuah;
    }
}