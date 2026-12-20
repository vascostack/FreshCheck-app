package com.vasco.freshcheck.helper;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class ImageUtils {

    private static final int MAKS_SISI = 1024;

    private ImageUtils() {
    }
    public static Bitmap uriKeBitmap(Context context, Uri uri) throws IOException {
        BitmapFactory.Options batas = new BitmapFactory.Options();
        batas.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, batas);
        }

        BitmapFactory.Options opsi = new BitmapFactory.Options();
        opsi.inSampleSize = hitungSampleSize(batas.outWidth, batas.outHeight, MAKS_SISI);
        Bitmap bitmap;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, opsi);
        }
        if (bitmap == null) {
            throw new IOException("Gambar tidak dapat dibaca");
        }

        int derajat = bacaRotasi(context, uri);
        if (derajat != 0) {
            bitmap = putar(bitmap, derajat);
        }
        return bitmap;
    }
    public static Bitmap resizeBitmap(Bitmap bitmap, int ukuran) {
        return Bitmap.createScaledBitmap(bitmap, ukuran, ukuran, true);
    }

    public static String simpanFoto(Context context, Bitmap bitmap) throws IOException {
        File folder = new File(context.getFilesDir(), "foto");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IOException("Gagal membuat folder foto");
        }
        File file = new File(folder, "foto_" + System.currentTimeMillis() + ".jpg");
        try (OutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
        }
        return file.getAbsolutePath();
    }

    public static boolean hapusFoto(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        File file = new File(path);
        return file.exists() && file.delete();
    }

    public static Bitmap muatBitmapDariPath(String path, int maksSisi) {
        if (path == null || !new File(path).exists()) {
            return null;
        }
        BitmapFactory.Options batas = new BitmapFactory.Options();
        batas.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, batas);

        BitmapFactory.Options opsi = new BitmapFactory.Options();
        opsi.inSampleSize = hitungSampleSize(batas.outWidth, batas.outHeight, maksSisi);
        return BitmapFactory.decodeFile(path, opsi);
    }

    private static int hitungSampleSize(int lebar, int tinggi, int maksSisi) {
        int sample = 1;
        while (Math.max(lebar, tinggi) / sample > maksSisi) {
            sample *= 2;
        }
        return sample;
    }
    private static int bacaRotasi(Context context, Uri uri) {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return 0;
            }
            ExifInterface exif = new ExifInterface(in);
            int orientasi = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientasi) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (IOException e) {
            return 0;
        }
    }

    private static Bitmap putar(Bitmap bitmap, int derajat) {
        Matrix matriks = new Matrix();
        matriks.postRotate(derajat);
        Bitmap hasil = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matriks, true);
        if (hasil != bitmap) {
            bitmap.recycle();
        }
        return hasil;
    }
}