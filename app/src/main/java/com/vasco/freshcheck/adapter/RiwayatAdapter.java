package com.vasco.freshcheck.adapter;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.vasco.freshcheck.R;
import com.vasco.freshcheck.helper.ImageUtils;
import com.vasco.freshcheck.model.RiwayatItem;

import java.util.ArrayList;
import java.util.List;

// Menghubungkan daftar RiwayatItem dengan tampilan baris (item_riwayat.xml) di RecyclerView
public class RiwayatAdapter extends RecyclerView.Adapter<RiwayatAdapter.ViewHolder> {

    // Dipanggil saat satu baris riwayat diklik
    public interface OnItemClickListener {
        void onItemClick(RiwayatItem item);
    }

    private static final int WARNA_SEGAR = Color.parseColor("#2E7D32");   // hijau
    private static final int WARNA_BUSUK = Color.parseColor("#C62828");   // merah
    private static final int UKURAN_THUMBNAIL = 200;                       // piksel

    private final List<RiwayatItem> daftar = new ArrayList<>();
    private final OnItemClickListener listener;

    public RiwayatAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    // Mengganti seluruh isi daftar lalu menyegarkan tampilan
    public void setData(List<RiwayatItem> dataBaru) {
        daftar.clear();
        daftar.addAll(dataBaru);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_riwayat, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RiwayatItem item = daftar.get(position);

        holder.tvJudul.setText(item.getNamaBuah() + " - " + item.getNamaKondisi());
        holder.tvJudul.setTextColor(
                "Busuk".equals(item.getNamaKondisi()) ? WARNA_BUSUK : WARNA_SEGAR);

        int persen = Math.round(item.getAkurasi() * 100);
        holder.tvAkurasi.setText("Akurasi " + persen + "%");
        holder.tvTanggal.setText(item.getTanggalScan() + "  |  " + item.getSumber());

        // Foto kecil. Jika file tidak ada (misalnya sudah terhapus), tampilkan ikon bawaan.
        Bitmap foto = ImageUtils.muatBitmapDariPath(item.getPathFoto(), UKURAN_THUMBNAIL);
        if (foto != null) {
            holder.imgFoto.setImageBitmap(foto);
        } else {
            holder.imgFoto.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return daftar.size();
    }

    // Menyimpan referensi ke komponen di dalam satu baris
    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView imgFoto;
        final TextView tvJudul;
        final TextView tvAkurasi;
        final TextView tvTanggal;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgFoto = itemView.findViewById(R.id.imgFoto);
            tvJudul = itemView.findViewById(R.id.tvJudul);
            tvAkurasi = itemView.findViewById(R.id.tvAkurasi);
            tvTanggal = itemView.findViewById(R.id.tvTanggal);
        }
    }
}