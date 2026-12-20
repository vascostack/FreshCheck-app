package com.vasco.freshcheck.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vasco.freshcheck.model.Buah;
import com.vasco.freshcheck.model.InfoBuah;
import com.vasco.freshcheck.model.Kondisi;

import java.util.ArrayList;
import java.util.List;

public class InfoBuahDao {

    private final DatabaseHelper dbHelper;

    public InfoBuahDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public InfoBuah getByLabel(String label) {
        if (label == null) {
            return null;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT i.id_info, i.id_buah, i.id_kondisi, i.label_model, i.saran, "
                + "b.nama_buah, k.nama_kondisi "
                + "FROM info_buah i "
                + "JOIN buah b ON i.id_buah = b.id_buah "
                + "JOIN kondisi k ON i.id_kondisi = k.id_kondisi "
                + "WHERE i.label_model = ?";

        try (Cursor c = db.rawQuery(sql, new String[]{label.trim()})) {
            if (c.moveToFirst()) {
                return new InfoBuah(
                        c.getInt(0),
                        c.getInt(1),
                        c.getInt(2),
                        c.getString(3),
                        c.getString(4),
                        c.getString(5),
                        c.getString(6));
            }
        }
        return null;
    }

    public List<Buah> getDaftarBuah() {
        List<Buah> hasil = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT id_buah, nama_buah FROM buah ORDER BY nama_buah", null)) {
            while (c.moveToNext()) {
                hasil.add(new Buah(c.getInt(0), c.getString(1)));
            }
        }
        return hasil;
    }

    public List<Kondisi> getDaftarKondisi() {
        List<Kondisi> hasil = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT id_kondisi, nama_kondisi FROM kondisi ORDER BY id_kondisi", null)) {
            while (c.moveToNext()) {
                hasil.add(new Kondisi(c.getInt(0), c.getString(1)));
            }
        }
        return hasil;
    }
}