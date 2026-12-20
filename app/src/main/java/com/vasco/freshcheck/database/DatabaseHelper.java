package com.vasco.freshcheck.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "freshcheck.db";
    private static final int DB_VERSION = 2;
    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE buah ("
                + "id_buah INTEGER PRIMARY KEY, "
                + "nama_buah TEXT NOT NULL)");

        db.execSQL("CREATE TABLE kondisi ("
                + "id_kondisi INTEGER PRIMARY KEY, "
                + "nama_kondisi TEXT NOT NULL)");

        db.execSQL("CREATE TABLE info_buah ("
                + "id_info INTEGER PRIMARY KEY, "
                + "id_buah INTEGER NOT NULL, "
                + "id_kondisi INTEGER NOT NULL, "
                + "label_model TEXT NOT NULL UNIQUE, "
                + "saran TEXT, "
                + "FOREIGN KEY (id_buah) REFERENCES buah(id_buah), "
                + "FOREIGN KEY (id_kondisi) REFERENCES kondisi(id_kondisi))");

        db.execSQL("CREATE TABLE riwayat_scan ("
                + "id_scan INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "id_pengguna TEXT, "
                + "id_info INTEGER NOT NULL, "
                + "path_foto TEXT, "
                + "akurasi REAL, "
                + "sumber TEXT, "
                + "tanggal_scan TEXT, "
                + "FOREIGN KEY (id_info) REFERENCES info_buah(id_info))");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_riwayat_pengguna "
                + "ON riwayat_scan(id_pengguna)");

        isiDataAwal(db);
    }
    @Override
    public void onUpgrade(SQLiteDatabase db, int versiLama, int versiBaru) {
        // Migrasi bertahap TANPA menghapus tabel/data lama.
        // Riwayat lama dibiarkan tanpa pemilik (id_pengguna NULL) dan tidak
        // ditampilkan ke akun mana pun.
        if (versiLama < 2) {
            db.execSQL("ALTER TABLE riwayat_scan ADD COLUMN id_pengguna TEXT");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_riwayat_pengguna "
                    + "ON riwayat_scan(id_pengguna)");
        }
    }
    private void isiDataAwal(SQLiteDatabase db) {
        // Tabel buah
        tambahBuah(db, 1, "Apel");
        tambahBuah(db, 2, "Pisang");
        tambahBuah(db, 3, "Jeruk");

        // Tabel kondisi
        tambahKondisi(db, 1, "Segar");
        tambahKondisi(db, 2, "Busuk");

        // Tabel info_buah: 6 kombinasi buah x kondisi (urutan sama dengan labels.txt)
        tambahInfo(db, 1, 1, 1, "freshapples",
                "Apel masih segar dan layak dikonsumsi. Simpan di tempat sejuk atau di kulkas agar lebih awet.");
        tambahInfo(db, 2, 2, 1, "freshbanana",
                "Pisang masih segar dan layak dikonsumsi. Simpan pada suhu ruang dan hindari sinar matahari langsung.");
        tambahInfo(db, 3, 3, 1, "freshoranges",
                "Jeruk masih segar dan layak dikonsumsi. Simpan di tempat sejuk dan kering, atau di kulkas agar lebih awet.");
        tambahInfo(db, 4, 1, 2, "rottenapples",
                "Apel sudah busuk. Sebaiknya tidak dikonsumsi dan segera dibuang agar tidak ikut merusak buah lain.");
        tambahInfo(db, 5, 2, 2, "rottenbanana",
                "Pisang sudah busuk. Sebaiknya tidak dikonsumsi dan segera dibuang agar tidak ikut merusak buah lain.");
        tambahInfo(db, 6, 3, 2, "rottenoranges",
                "Jeruk sudah busuk. Sebaiknya tidak dikonsumsi dan segera dibuang agar tidak ikut merusak buah lain.");
    }

    private void tambahBuah(SQLiteDatabase db, int id, String nama) {
        ContentValues v = new ContentValues();
        v.put("id_buah", id);
        v.put("nama_buah", nama);
        db.insert("buah", null, v);
    }

    private void tambahKondisi(SQLiteDatabase db, int id, String nama) {
        ContentValues v = new ContentValues();
        v.put("id_kondisi", id);
        v.put("nama_kondisi", nama);
        db.insert("kondisi", null, v);
    }

    private void tambahInfo(SQLiteDatabase db, int idInfo, int idBuah, int idKondisi,
                            String labelModel, String saran) {
        ContentValues v = new ContentValues();
        v.put("id_info", idInfo);
        v.put("id_buah", idBuah);
        v.put("id_kondisi", idKondisi);
        v.put("label_model", labelModel);
        v.put("saran", saran);
        db.insert("info_buah", null, v);
    }
}