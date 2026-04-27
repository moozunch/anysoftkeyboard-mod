package com.anysoftkeyboard.keystrokemod;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface SessionLogDao {
    
    // Memasukkan data sesi baru setelah partisipan selesai mengetik
    @Insert
    void insert(SessionLog log);

    // Mengambil semua data yang belum terkirim ke server (isSynced = 0)
    @Query("SELECT * FROM session_logs WHERE isSynced = 0")
    List<SessionLog> getUnsyncedLogs();

    // Memperbarui status data (misal: isSynced menjadi true setelah sukses dikirim)
    @Update
    void update(SessionLog log);

    // Menghapus data yang sudah terkirim agar memori HP mahasiswa tidak penuh
    @Query("DELETE FROM session_logs WHERE isSynced = 1")
    void deleteSyncedLogs();
}