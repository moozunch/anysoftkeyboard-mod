package com.anysoftkeyboard.keystrokemod;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "session_logs")
public class SessionLog {
    @PrimaryKey
    @NonNull
    public String sessionId = "";
    
    public long startTimestamp;
    public long durationMs;
    public String timeOfDay;
    
    public int totalKeystrokes;
    public float typingSpeedCpm;
    public float backspaceRate;
    
    public float htMean;
    public float htStdDev;
    public long htMax;
    public long htMin;
    
    public float ftMean;
    public float ftStdDev;
    
    public float pfrMean;
    
    public boolean isSynced = false;
}