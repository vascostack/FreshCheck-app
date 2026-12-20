package com.vasco.freshcheck.model;

public class HasilKlasifikasi {
    private final String labelModel;
    private final float akurasi;

    public HasilKlasifikasi(String labelModel, float akurasi) {
        this.labelModel = labelModel;
        this.akurasi = akurasi;
    }
    public String getLabelModel() { return labelModel; }
    public float getAkurasi() { return akurasi; }
}