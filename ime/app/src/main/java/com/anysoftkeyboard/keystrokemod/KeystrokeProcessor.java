package com.anysoftkeyboard.keystrokemod;

import android.content.Context;
import android.util.Log;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

public class KeystrokeProcessor {
    private static final String TAG = "KeystrokeSkripsi";
    private static final ConcurrentHashMap<Integer, Long> activePresses = new ConcurrentHashMap<>();

    // Context untuk Database
    private static Context appContext;

    // Variabel Konteks Sesi
    private static long lastReleaseTime = 0;
    private static long sessionStartTime = 0;
    private static int totalKeystrokes = 0;
    private static int backspaceCount = 0;

    // Array Penyimpanan Sementara di RAM
    private static final List<Long> holdTimes = new ArrayList<>();
    private static final List<Long> flightTimes = new ArrayList<>();
    private static final List<Float> pfrs = new ArrayList<>();

    public enum KeyCategory { ALPHANUMERIC, SPACE, BACKSPACE, ENTER, OTHER }

    // INISIALISASI CONTEXT DARI ANYSOFTKEYBOARD
    public static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    public static void processPress(int primaryCode) {
        if (activePresses.containsKey(primaryCode)) return;

        long timestamp = System.currentTimeMillis();

        if (lastReleaseTime > 0 && (timestamp - lastReleaseTime) > 5000) {
            tutupDanEvaluasiSesi(timestamp);
        }

        if (totalKeystrokes == 0) {
            sessionStartTime = timestamp;
        }

        activePresses.put(primaryCode, timestamp);
        totalKeystrokes++;

        KeyCategory category = categorizeKey(primaryCode);
        if (category == KeyCategory.BACKSPACE) {
            backspaceCount++;
        }

        if (lastReleaseTime > 0) {
            long ft = timestamp - lastReleaseTime;
            if (ft <= 5000) {
                flightTimes.add(ft);
            }
        }
    }

    public static void processRelease(int primaryCode) {
        long releaseTime = System.currentTimeMillis();
        Long pressTime = activePresses.remove(primaryCode);

        if (pressTime != null) {
            long ht = releaseTime - pressTime;
            holdTimes.add(ht);

            if (!flightTimes.isEmpty()) {
                long lastFt = flightTimes.get(flightTimes.size() - 1);
                if (lastFt > 0) {
                    pfrs.add((float) ht / lastFt);
                }
            }
            lastReleaseTime = releaseTime;
        }
    }

    private static void tutupDanEvaluasiSesi(long currentTimestamp) {
        if (totalKeystrokes >= 5) {
            long durationMs = lastReleaseTime - sessionStartTime;
            
            float cpm = 0;
            if (durationMs > 0) {
                cpm = ((float) totalKeystrokes / durationMs) * 60000f;
            }
            float backspaceRate = ((float) backspaceCount / totalKeystrokes) * 100f;
            String timeOfDay = getCircadianTime(sessionStartTime);

            float htMean = calculateMean(holdTimes);
            float htStdDev = calculateStdDev(holdTimes, htMean);
            long htMax = holdTimes.isEmpty() ? 0 : Collections.max(holdTimes);
            long htMin = holdTimes.isEmpty() ? 0 : Collections.min(holdTimes);

            float ftMean = calculateMean(flightTimes);
            float ftStdDev = calculateStdDev(flightTimes, ftMean);
            float pfrMean = calculateFloatMean(pfrs);

            Log.e(TAG, "==== AGREGASI SESI SELESAI ====");
            Log.e(TAG, "HT Mean: " + htMean + " | FT Mean: " + ftMean);

            // --- SIMPAN KE ROOM DATABASE SQLite ---
            if (appContext != null) {
                SessionLog logData = new SessionLog();
                logData.sessionId = UUID.randomUUID().toString(); // ID unik
                logData.startTimestamp = sessionStartTime;
                logData.durationMs = durationMs;
                logData.timeOfDay = timeOfDay;
                logData.totalKeystrokes = totalKeystrokes;
                logData.typingSpeedCpm = cpm;
                logData.backspaceRate = backspaceRate;
                logData.htMean = htMean;
                logData.htStdDev = htStdDev;
                logData.htMax = htMax;
                logData.htMin = htMin;
                logData.ftMean = ftMean;
                logData.ftStdDev = ftStdDev;
                logData.pfrMean = pfrMean;
                logData.isSynced = false;

                // Jalankan proses simpan di Background Thread
                Executors.newSingleThreadExecutor().execute(() -> {
                    KeystrokeDatabase db = KeystrokeDatabase.getDatabase(appContext);
                    db.sessionLogDao().insert(logData);
                    
                    // TEST BACA DATABASE: Ambil hitungan total baris
                    int count = db.sessionLogDao().getUnsyncedLogs().size();
                    Log.e(TAG, "=> DB SUCCESS: Data aman di SQLite! Total data antre: " + count + " sesi.");
                });
            } else {
                Log.e(TAG, "=> DB ERROR: Context belum di-inisialisasi!");
            }
        }
        resetSesi();
    }

    private static void resetSesi() {
        holdTimes.clear();
        flightTimes.clear();
        pfrs.clear();
        activePresses.clear();
        totalKeystrokes = 0;
        backspaceCount = 0;
        sessionStartTime = 0;
    }

    private static float calculateMean(List<Long> data) {
        if (data.isEmpty()) return 0;
        long sum = 0;
        for (long d : data) sum += d;
        return (float) sum / data.size();
    }

    private static float calculateFloatMean(List<Float> data) {
        if (data.isEmpty()) return 0;
        float sum = 0;
        for (float d : data) sum += d;
        return sum / data.size();
    }

    private static float calculateStdDev(List<Long> data, float mean) {
        if (data.size() < 2) return 0;
        double sum = 0;
        for (long d : data) {
            sum += Math.pow(d - mean, 2);
        }
        return (float) Math.sqrt(sum / (data.size() - 1));
    }

    private static String getCircadianTime(long timestamp) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(timestamp);
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        if (hour >= 0 && hour < 6) return "Tidur/Larut Malam";
        if (hour >= 6 && hour < 12) return "Pagi";
        if (hour >= 12 && hour < 18) return "Siang";
        return "Malam";
    }

    private static KeyCategory categorizeKey(int code) {
        if (Character.isLetterOrDigit(code)) return KeyCategory.ALPHANUMERIC;
        if (code == 32) return KeyCategory.SPACE;
        if (code == -5) return KeyCategory.BACKSPACE;
        if (code == 10) return KeyCategory.ENTER;
        return KeyCategory.OTHER;
    }
}