package com.anysoftkeyboard.keystrokemod;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {SessionLog.class}, version = 1, exportSchema = false)
public abstract class KeystrokeDatabase extends RoomDatabase {
    
    public abstract SessionLogDao sessionLogDao();

    private static volatile KeystrokeDatabase INSTANCE;

    public static KeystrokeDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (KeystrokeDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                            KeystrokeDatabase.class, "keystroke_db")
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}