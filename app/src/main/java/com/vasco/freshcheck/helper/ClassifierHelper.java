package com.vasco.freshcheck.helper;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;

import com.vasco.freshcheck.model.HasilKlasifikasi;

import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

// Memuat model.tflite dan labels.txt dari folder assets, lalu menjalankan klasifikasi.
// Model sudah berisi normalisasi (piksel 0-255 -> 0-1), jadi di sini cukup
// memasukkan nilai piksel mentah 0-255 dalam urutan R, G, B.
public class ClassifierHelper {

    private static final String NAMA_MODEL = "model.tflite";
    private static final String NAMA_LABEL = "labels.txt";

    private final Context context;
    private Interpreter interpreter;
    private List<String> labels;
    private int ukuranInput;   // diambil dari model (128)

    // Melempar IOException jika model atau label gagal dimuat
    public ClassifierHelper(Context context) throws IOException {
        this.context = context.getApplicationContext();
        muatLabel();
        muatModel();
    }

    // Membaca labels.txt: satu kelas per baris, urutan = nomor keluaran model
    private void muatLabel() throws IOException {
        labels = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open(NAMA_LABEL)))) {
            String baris;
            while ((baris = reader.readLine()) != null) {
                String nama = baris.trim();
                if (!nama.isEmpty()) {
                    labels.add(nama);
                }
            }
        }
        if (labels.isEmpty()) {
            throw new IOException("labels.txt kosong");
        }
    }

    // Memuat model.tflite dari assets lalu membuat Interpreter
    private void muatModel() throws IOException {
        MappedByteBuffer buffer;
        try (AssetFileDescriptor fd = context.getAssets().openFd(NAMA_MODEL);
             FileInputStream in = new FileInputStream(fd.getFileDescriptor())) {
            FileChannel channel = in.getChannel();
            buffer = channel.map(FileChannel.MapMode.READ_ONLY,
                    fd.getStartOffset(), fd.getDeclaredLength());
        }

        try {
            interpreter = new Interpreter(buffer);
        } catch (IllegalArgumentException e) {
            throw new IOException("Model tidak dapat dimuat: " + e.getMessage(), e);
        }

        // Bentuk input model: [1, tinggi, lebar, 3]
        ukuranInput = interpreter.getInputTensor(0).shape()[1];

        // Jumlah keluaran model harus sama dengan jumlah baris di labels.txt
        int jumlahKeluaran = interpreter.getOutputTensor(0).shape()[1];
        if (jumlahKeluaran != labels.size()) {
            tutup();
            throw new IOException("Jumlah label (" + labels.size()
                    + ") berbeda dengan keluaran model (" + jumlahKeluaran + ")");
        }
    }

    // Menjalankan klasifikasi pada satu gambar. Mengembalikan kelas dengan probabilitas tertinggi.
    public synchronized HasilKlasifikasi klasifikasi(Bitmap bitmap) {
        if (interpreter == null) {
            throw new IllegalStateException("Model sudah ditutup");
        }

        // 1. Ubah ukuran gambar sesuai input model
        Bitmap kecil = ImageUtils.resizeBitmap(bitmap, ukuranInput);

        // 2. Isi buffer input: tinggi x lebar x 3 angka float (R, G, B bernilai 0-255)
        ByteBuffer input = ByteBuffer.allocateDirect(4 * ukuranInput * ukuranInput * 3);
        input.order(ByteOrder.nativeOrder());
        int[] piksel = new int[ukuranInput * ukuranInput];
        kecil.getPixels(piksel, 0, ukuranInput, 0, 0, ukuranInput, ukuranInput);
        for (int p : piksel) {
            input.putFloat((p >> 16) & 0xFF);   // merah
            input.putFloat((p >> 8) & 0xFF);    // hijau
            input.putFloat(p & 0xFF);           // biru
        }
        input.rewind();

        // 3. Jalankan model
        float[][] keluaran = new float[1][labels.size()];
        interpreter.run(input, keluaran);

        // 4. Ambil kelas dengan probabilitas tertinggi
        int terbaik = 0;
        for (int i = 1; i < keluaran[0].length; i++) {
            if (keluaran[0][i] > keluaran[0][terbaik]) {
                terbaik = i;
            }
        }

        if (kecil != bitmap) {
            kecil.recycle();
        }
        return new HasilKlasifikasi(labels.get(terbaik), keluaran[0][terbaik]);
    }

    // Melepas model dari memori. Panggil di onDestroy() Activity.
    public synchronized void tutup() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
    }
}