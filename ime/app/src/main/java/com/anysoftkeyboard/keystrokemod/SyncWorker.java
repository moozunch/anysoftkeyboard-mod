package com.anysoftkeyboard.keystrokemod;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.gson.Gson;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class SyncWorker extends Worker {
    private static final String TAG = "KeystrokeSkripsi";
    // TODO: Ganti URL ini dengan endpoint API Laravel kamu nanti
    private static final String API_URL = "https://webhook.site/63eae09f-8077-480b-81b6-f55a23a3987c";

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        KeystrokeDatabase db = KeystrokeDatabase.getDatabase(getApplicationContext());
        SessionLogDao dao = db.sessionLogDao();

        // 1. Ambil data yang belum terkirim
        List<SessionLog> unsyncedLogs = dao.getUnsyncedLogs();
        if (unsyncedLogs.isEmpty()) {
            return Result.success(); // Tidak ada data, task selesai.
        }

        Log.e(TAG, "Mencoba mengirim " + unsyncedLogs.size() + " sesi ke server...");

        try {
            // 2. Ubah List Java menjadi format JSON (memanfaatkan library Gson)
            Gson gson = new Gson();
            String jsonPayload = gson.toJson(unsyncedLogs);

            // 3. Konfigurasi HTTP POST request ke server Laravel
            URL url = new URL(API_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setDoOutput(true);

            // Kirim JSON
            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = jsonPayload.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            // 4. Cek respon dari server
            int responseCode = conn.getResponseCode();
            if (responseCode == 200 || responseCode == 201) {
                Log.e(TAG, "=> API SUCCESS! Data berhasil dikirim.");
                
                // 5. Update status data lokal menjadi isSynced = true, lalu hapus
                for (SessionLog log : unsyncedLogs) {
                    log.isSynced = true;
                    dao.update(log);
                }
                dao.deleteSyncedLogs(); // Bersihkan memori HP partisipan
                Log.e(TAG, "=> MEMORI DIBERSIHKAN: Data lokal yang terkirim telah dihapus.");
                
                return Result.success();
            } else {
                Log.e(TAG, "=> API FAILED: Server merespons dengan kode " + responseCode);
                return Result.retry(); // Coba lagi nanti jika server error
            }

        } catch (Exception e) {
            Log.e(TAG, "=> NETWORK ERROR: " + e.getMessage());
            return Result.retry(); // Coba lagi nanti jika tidak ada sinyal internet
        }
    }
}