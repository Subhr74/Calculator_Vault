package com.example.calculator;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.io.File;
import java.util.List;

public class FileAdapter extends RecyclerView.Adapter<FileAdapter.VH> {

    public interface OnFileActionListener {
        void onDelete(File file, int position);
        void onOpen(File file);
    }

    private final List<File>           files;
    private final OnFileActionListener listener;

    public FileAdapter(List<File> files, OnFileActionListener listener) {
        this.files    = files;
        this.listener = listener;
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_file, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        File file = files.get(pos);
        h.tvFileName.setText(file.getName());
        h.tvFileSize.setText(formatSize(file.length()));
        h.ivFileIcon.setImageResource(iconForFile(file.getName()));
        h.btnDelete.setOnClickListener(v -> listener.onDelete(file, h.getAdapterPosition()));
        h.itemView.setOnClickListener(v -> listener.onOpen(file));
    }

    @Override public int getItemCount() { return files.size(); }

    // Pick icon based on file extension
    private int iconForFile(String name) {
        String lower = name.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".png") || lower.endsWith(".gif"))
            return android.R.drawable.ic_menu_gallery;
        if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".avi"))
            return android.R.drawable.ic_media_play;
        if (lower.endsWith(".pdf"))
            return android.R.drawable.ic_menu_agenda;
        return android.R.drawable.ic_menu_save;
    }

    // Convert bytes to readable string
    private String formatSize(long bytes) {
        if (bytes < 1024)        return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024));
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView    tvFileName, tvFileSize;
        ImageView   ivFileIcon;
        ImageButton btnDelete;

        VH(View v) {
            super(v);
            tvFileName = v.findViewById(R.id.tvFileName);
            tvFileSize = v.findViewById(R.id.tvFileSize);
            ivFileIcon = v.findViewById(R.id.ivFileIcon);
            btnDelete  = v.findViewById(R.id.btnDelete);
        }
    }
}