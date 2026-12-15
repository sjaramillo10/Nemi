package dev.sjaramillo.nemi.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public final class NemiDatabase extends SQLiteOpenHelper {
    public NemiDatabase(Context context) {
        super(context, "nemi-db", null, 2);
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL(StepQueries.CREATE_DAILY_STEPS);
        createHours(database);
    }

    private static void createHours(SQLiteDatabase database) {
        database.execSQL(StepQueries.CREATE_HOURLY_STEPS);
        database.execSQL(StepQueries.INDEX_HOURS);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion == 2) {
            createHours(database);
            return;
        }
        throw new IllegalStateException(
                "Unsupported Nemi database upgrade from " + oldVersion + " to " + newVersion);
    }
}
