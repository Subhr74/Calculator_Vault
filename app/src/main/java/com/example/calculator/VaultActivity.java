package com.example.calculator;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class VaultActivity extends AppCompatActivity {

    private static final String VAULT_FOLDER  = ".Calculator_Vault";
    private static final int    PERM_REQUEST  = 100;

    private RecyclerView recyclerView;
    private TextView     tvEmpty, tvStoragePath;
    private FileAdapter  adapter;
    private List<File>   fileList = new ArrayList<>();

    private ActivityResultLauncher<String[]> filePickerLauncher;

    // ── onCreate ─────────────────────────────────────────────────
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vault);

        tvEmpty       = findViewById(R.id.tvEmpty);
        tvStoragePath = findViewById(R.id.tvStoragePath);
        recyclerView  = findViewById(R.id.recyclerView);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FileAdapter(fileList, new FileAdapter.OnFileActionListener() {
            @Override public void onDelete(File file, int position) { confirmDelete(file, position); }
            @Override public void onOpen(File file)                  { openFile(file); }
        });
        recyclerView.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddFile).setOnClickListener(v -> pickFile());

        // Register file picker — accepts every file type
        filePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        // Take persistent permission so we can read the URI
                        getContentResolver().takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        importFile(uri);
                    }
                }
        );

        checkPermissionsAndLoad();
    }

    // ── Reload when returning from Settings ──────────────────────
    @Override
    protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) loadVaultFiles();
        }
    }

    // ── Permissions ───────────────────────────────────────────────
    private void checkPermissionsAndLoad() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                showPermissionDialog();
            } else {
                loadVaultFiles();
            }
        } else {
            if (ContextCompat.checkSelfPermission(this,
                    Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{
                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                        }, PERM_REQUEST);
            } else {
                loadVaultFiles();
            }
        }
    }

    private void showPermissionDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Storage Permission Required")
                .setMessage("Please grant 'All Files Access' so the vault can save files on your device.")
                .setPositiveButton("Open Settings", (d, w) -> {
                    Intent i = new Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                })
                .setNegativeButton("Cancel", (d, w) -> finish())
                .setCancelable(false)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int req, @NonNull String[] perms,
                                           @NonNull int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == PERM_REQUEST && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            loadVaultFiles();
        } else {
            Toast.makeText(this, "Storage permission denied.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    // ── Vault directory ───────────────────────────────────────────
    private File getVaultDir() {
        File base;

        // Try SD card, fall back to internal app storage
        File external = Environment.getExternalStorageDirectory();
        if (external != null && external.canWrite()) {
            base = new File(external, VAULT_FOLDER);
        } else {
            base = new File(getFilesDir(), VAULT_FOLDER);
        }

        if (!base.exists()) {
            boolean made = base.mkdirs();
            if (!made) {
                // Last resort: use app-private internal storage
                base = new File(getFilesDir(), VAULT_FOLDER);
                base.mkdirs();
            }
        }

        tvStoragePath.setText("Vault: " + base.getAbsolutePath());
        return base;
    }

    // ── Load files ────────────────────────────────────────────────
    private void loadVaultFiles() {
        fileList.clear();
        File vault = getVaultDir();
        File[] files = vault.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isFile()) fileList.add(f);
            }
        }
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(fileList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ── Pick file ─────────────────────────────────────────────────
    private void pickFile() {
        filePickerLauncher.launch(new String[]{"*/*"});
    }

    // ── Import file from URI — runs on background thread ─────────
    private void importFile(Uri uri) {
        Toast.makeText(this, "Importing file…", Toast.LENGTH_SHORT).show();

        new AsyncTask<Void, Void, String>() {
            File destFile;

            @Override
            protected String doInBackground(Void... v) {
                try {
                    String fileName = getFileNameFromUri(uri);
                    if (fileName == null || fileName.isEmpty()) {
                        fileName = "file_" + System.currentTimeMillis();
                    }

                    // If a file with same name exists, add a number suffix
                    destFile = new File(getVaultDir(), fileName);
                    if (destFile.exists()) {
                        String base = fileName.contains(".")
                                ? fileName.substring(0, fileName.lastIndexOf("."))
                                : fileName;
                        String ext  = fileName.contains(".")
                                ? fileName.substring(fileName.lastIndexOf("."))
                                : "";
                        int count = 1;
                        while (destFile.exists()) {
                            destFile = new File(getVaultDir(), base + "(" + count++ + ")" + ext);
                        }
                    }

                    // Open the source stream via ContentResolver
                    ContentResolver resolver = getContentResolver();
                    InputStream in  = resolver.openInputStream(uri);
                    if (in == null) return "Cannot read the selected file.";

                    OutputStream out = new FileOutputStream(destFile);
                    byte[] buffer = new byte[8192];
                    int    bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                    in.close();
                    out.flush();
                    out.close();
                    return null; // null = success

                } catch (IOException e) {
                    return "Error: " + e.getMessage();
                } catch (SecurityException e) {
                    return "Permission denied: " + e.getMessage();
                }
            }

            @Override
            protected void onPostExecute(String error) {
                if (error == null) {
                    // Success
                    fileList.add(destFile);
                    adapter.notifyItemInserted(fileList.size() - 1);
                    tvEmpty.setVisibility(View.GONE);
                    Toast.makeText(VaultActivity.this,
                            "✓ " + destFile.getName() + " added to vault",
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(VaultActivity.this, error, Toast.LENGTH_LONG).show();
                }
            }
        }.execute();
    }

    // ── Get real file name from URI ───────────────────────────────
    private String getFileNameFromUri(Uri uri) {
        String name = null;

        // Try to get name from ContentResolver (works for most files)
        if (uri.getScheme() != null && uri.getScheme().equals("content")) {
            try (Cursor cursor = getContentResolver().query(
                    uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (col >= 0) name = cursor.getString(col);
                }
            } catch (Exception e) {
                // Fallback below
            }
        }

        // Fallback: extract from URI path
        if (name == null) {
            String path = uri.getPath();
            if (path != null) {
                name = path.contains("/")
                        ? path.substring(path.lastIndexOf("/") + 1)
                        : path;
            }
        }

        return name;
    }

    // ── Delete file ───────────────────────────────────────────────
    private void confirmDelete(File file, int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete File")
                .setMessage("Permanently delete \"" + file.getName() + "\" from the vault?")
                .setPositiveButton("Delete", (d, w) -> {
                    if (file.delete()) {
                        fileList.remove(position);
                        adapter.notifyItemRemoved(position);
                        adapter.notifyItemRangeChanged(position, fileList.size());
                        tvEmpty.setVisibility(fileList.isEmpty() ? View.VISIBLE : View.GONE);
                        Toast.makeText(this, "File deleted", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Could not delete file", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Open / view file using FileProvider ───────────────────────
    private void openFile(File file) {
        try {
            Uri fileUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    file
            );

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(fileUri, getMimeType(file.getName()));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            startActivity(Intent.createChooser(intent, "Open with…"));

        } catch (Exception e) {
            Toast.makeText(this,
                    "No app found to open this file type.", Toast.LENGTH_SHORT).show();
        }
    }

    // ── MIME type helper ──────────────────────────────────────────
    private String getMimeType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".jpg")  || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".png"))  return "image/png";
        if (n.endsWith(".gif"))  return "image/gif";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".mp4"))  return "video/mp4";
        if (n.endsWith(".mkv"))  return "video/x-matroska";
        if (n.endsWith(".avi"))  return "video/x-msvideo";
        if (n.endsWith(".mp3"))  return "audio/mpeg";
        if (n.endsWith(".wav"))  return "audio/wav";
        if (n.endsWith(".pdf"))  return "application/pdf";
        if (n.endsWith(".txt"))  return "text/plain";
        if (n.endsWith(".zip"))  return "application/zip";
        return "*/*";
    }
}