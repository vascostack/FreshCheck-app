package com.vasco.freshcheck.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vasco.freshcheck.model.RiwayatItem;
import com.vasco.freshcheck.model.RiwayatScan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DAO riwayat scan.
 *
 * Seluruh query WAJIB dibatasi Firebase UID pemilik data (kolom id_pengguna).
 * Riwayat lama (dari sebelum sistem akun) memiliki id_pengguna NULL dan
 * sengaja tidak pernah ditampilkan ke akun mana pun.
 */
public class RiwayatDao {

    private final DatabaseHelper dbHelper;

    private static final String SELECT_DASAR =
            "SELECT r.id_scan, r.path_foto, b.nama_buah, k.nama_kondisi, "
                    + "r.akurasi, r.sumber, r.tanggal_scan, i.saran "
                    + "FROM riwayat_scan r "
                    + "JOIN info_buah i ON r.id_info = i.id_info "
                    + "JOIN buah b ON i.id_buah = b.id_buah "
                    + "JOIN kondisi k ON i.id_kondisi = k.id_kondisi";

    private static final String URUTAN = " ORDER BY r.tanggal_scan DESC, r.id_scan DESC";

    public RiwayatDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    /**
     * Menyimpan hasil scan milik pengguna aktif.
     * Mengembalikan -1 bila UID kosong (tidak ada pengguna terautentikasi).
     */
    public long insert(RiwayatScan scan, String idPengguna) {
        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return -1;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("id_pengguna", idPengguna);
        v.put("id_info", scan.getIdInfo());
        v.put("path_foto", scan.getPathFoto());
        v.put("akurasi", scan.getAkurasi());
        v.put("sumber", scan.getSumber());
        v.put("tanggal_scan", scan.getTanggalScan());
        return db.insert("riwayat_scan", null, v);
    }

    public List<RiwayatItem> getAll(String idPengguna) {
        return filter(idPengguna, 0, 0, null, null);
    }

    public List<RiwayatItem> filter(String idPengguna, int idBuah, int idKondisi,
                                    String dari, String sampai) {
        List<RiwayatItem> hasil = new ArrayList<>();

        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return hasil;
        }

        StringBuilder sql = new StringBuilder(SELECT_DASAR);
        List<String> syarat = new ArrayList<>();
        List<String> args = new ArrayList<>();

        // Wajib: hanya data milik pengguna aktif.
        syarat.add("r.id_pengguna = ?");
        args.add(idPengguna);

        if (idBuah > 0) {
            syarat.add("b.id_buah = ?");
            args.add(String.valueOf(idBuah));
        }
        if (idKondisi > 0) {
            syarat.add("k.id_kondisi = ?");
            args.add(String.valueOf(idKondisi));
        }
        if (dari != null && !dari.trim().isEmpty()) {
            syarat.add("r.tanggal_scan >= ?");
            args.add(dari.trim() + " 00:00:00");
        }
        if (sampai != null && !sampai.trim().isEmpty()) {
            syarat.add("r.tanggal_scan <= ?");
            args.add(sampai.trim() + " 23:59:59");
        }

        for (int i = 0; i < syarat.size(); i++) {
            sql.append(i == 0 ? " WHERE " : " AND ").append(syarat.get(i));
        }
        sql.append(URUTAN);

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                hasil.add(bacaItem(c));
            }
        }
        return hasil;
    }

    /** Detail hanya dikembalikan jika baris tersebut milik UID aktif. */
    public RiwayatItem getById(int idScan, String idPengguna) {
        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return null;
        }

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = SELECT_DASAR + " WHERE r.id_scan = ? AND r.id_pengguna = ?";
        try (Cursor c = db.rawQuery(sql,
                new String[]{String.valueOf(idScan), idPengguna})) {
            if (c.moveToFirst()) {
                return bacaItem(c);
            }
        }
        return null;
    }

    public int delete(int idScan, String idPengguna) {
        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return 0;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.delete("riwayat_scan", "id_scan = ? AND id_pengguna = ?",
                new String[]{String.valueOf(idScan), idPengguna});
    }

    /** Menghapus riwayat milik UID aktif saja; data akun lain tidak tersentuh. */
    public int deleteAll(String idPengguna) {
        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return 0;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.delete("riwayat_scan", "id_pengguna = ?", new String[]{idPengguna});
    }

    public Map<String, Integer> hitungStatistik(String idPengguna) {
        Map<String, Integer> hasil = new LinkedHashMap<>();
        hasil.put("Segar", 0);
        hasil.put("Busuk", 0);

        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return hasil;
        }

        String sql = "SELECT k.nama_kondisi, COUNT(*) "
                + "FROM riwayat_scan r "
                + "JOIN info_buah i ON r.id_info = i.id_info "
                + "JOIN kondisi k ON i.id_kondisi = k.id_kondisi "
                + "WHERE r.id_pengguna = ? "
                + "GROUP BY k.nama_kondisi";

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(sql, new String[]{idPengguna})) {
            while (c.moveToNext()) {
                hasil.put(c.getString(0), c.getInt(1));
            }
        }
        return hasil;
    }

    public int totalScan(String idPengguna) {
        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return 0;
        }

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM riwayat_scan WHERE id_pengguna = ?",
                new String[]{idPengguna})) {
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
        }
        return 0;
    }

    /** Nama buah yang paling sering dipindai oleh UID aktif, atau null. */
    public String buahTerbanyak(String idPengguna) {
        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return null;
        }

        String sql = "SELECT b.nama_buah, COUNT(*) AS jumlah "
                + "FROM riwayat_scan r "
                + "JOIN info_buah i ON r.id_info = i.id_info "
                + "JOIN buah b ON i.id_buah = b.id_buah "
                + "WHERE r.id_pengguna = ? "
                + "GROUP BY b.id_buah "
                + "ORDER BY jumlah DESC, b.nama_buah ASC "
                + "LIMIT 1";

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(sql, new String[]{idPengguna})) {
            if (c.moveToFirst()) {
                return c.getString(0);
            }
        }
        return null;
    }

    /** Jumlah scan per jenis buah untuk chart, hanya milik UID aktif. */
    public Map<String, Integer> hitungPerBuah(String idPengguna) {
        Map<String, Integer> hasil = new LinkedHashMap<>();

        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            return hasil;
        }

        String sql = "SELECT b.nama_buah, COUNT(*) AS jumlah "
                + "FROM riwayat_scan r "
                + "JOIN info_buah i ON r.id_info = i.id_info "
                + "JOIN buah b ON i.id_buah = b.id_buah "
                + "WHERE r.id_pengguna = ? "
                + "GROUP BY b.id_buah "
                + "ORDER BY jumlah DESC, b.nama_buah ASC";

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(sql, new String[]{idPengguna})) {
            while (c.moveToNext()) {
                hasil.put(c.getString(0), c.getInt(1));
            }
        }
        return hasil;
    }

    private RiwayatItem bacaItem(Cursor c) {
        return new RiwayatItem(
                c.getInt(0),
                c.getString(1),
                c.getString(2),
                c.getString(3),
                c.getFloat(4),
                c.getString(5),
                c.getString(6),
                c.getString(7));
    }
}
