package dev.sjaramillo.nemi.data;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import dev.sjaramillo.nemi.State;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

public final class StepsRepository {
    private final NemiDatabase database;
    private final Executor main;
    private final State<Long> revision = new State<>(0L);

    public StepsRepository(NemiDatabase database, Executor main) {
        this.database = database;
        this.main = main;
    }

    public Runnable observeChanges(Runnable observer) {
        return revision.observe(ignored -> observer.run());
    }

    public List<DailySteps> getAll() {
        return readDays(1, DailySteps.LAST_SUPPORTED_EPOCH_DAY);
    }

    public List<DailySteps> readDays(LocalDate start, LocalDate end) {
        return readDays(Math.max(start.toEpochDay(), 1), end.toEpochDay());
    }

    private List<DailySteps> readDays(long firstDay, long lastDay) {
        var entries = new ArrayList<DailySteps>();
        try (Cursor rows = query(StepQueries.RESOLVED_DAYS_IN_ORDER, firstDay, lastDay)) {
            while (rows.moveToNext()) {
                entries.add(day(rows, 0));
            }
        }
        return List.copyOf(entries);
    }

    public StepHistoryStats historyStats() {
        try (Cursor rows = query(StepQueries.RESOLVED_STEP_STATS, 1,
                DailySteps.LAST_SUPPORTED_EPOCH_DAY)) {
            if (!rows.moveToFirst()) {
                throw new IllegalStateException("The history stats query returned no rows");
            }
            return new StepHistoryStats(rows.getLong(0), rows.isNull(1) ? null : day(rows, 1));
        }
    }

    public record History(List<DailySteps> days, List<HourlySteps> hours) {}

    public History snapshot() {
        var connection = database.getReadableDatabase();
        connection.beginTransactionNonExclusive();
        try {
            var history = new History(getAll(), readHours(1, DailySteps.LAST_SUPPORTED_EPOCH_DAY));
            connection.setTransactionSuccessful();
            return history;
        } finally {
            connection.endTransaction();
        }
    }

    public List<HourlySteps> readHours(long firstDay, long lastDay) {
        var hours = new ArrayList<HourlySteps>();
        try (Cursor rows = query(StepQueries.RESOLVED_HOURS, firstDay, lastDay)) {
            while (rows.moveToNext()) {
                hours.add(new HourlySteps(endpoint(rows, 0, 4), endpoint(rows, 2, 5),
                        rows.getLong(6), rows.getInt(7) != 0));
            }
        }
        return List.copyOf(hours);
    }

    private static OffsetDateTime endpoint(Cursor rows, int instant, int offset) {
        return Instant.ofEpochSecond(rows.getLong(instant), rows.getInt(instant + 1))
                .atOffset(ZoneOffset.ofTotalSeconds(rows.getInt(offset)));
    }

    public void importDailySteps(List<DailySteps> days) {
        importHistory(days, List.of());
    }

    public void importHistory(List<DailySteps> days, List<HourlySteps> hours) {
        write(connection -> {
            insertAll(connection, days.stream().map(day -> new Entry(day.day(), day.steps())).toList(), "BACKUP");
            insertHours(connection, hours, "BACKUP");
        });
    }

    void replaceHealthConnectWindow(HealthConnectStepCacheSynchronizer.Window window,
            HealthConnectSyncCoordinator.CommitGate gate) {
        write(gate, connection -> {
            connection.delete("daily_steps", "source = ? AND day BETWEEN ? AND ?",
                    new String[] {"HEALTH_CONNECT", Long.toString(window.start().toEpochDay()),
                            Long.toString(window.end().toEpochDay())});
            connection.delete("hourly_steps", "source = ? AND start_sec >= ? AND start_sec < ?",
                    new String[] {"HEALTH_CONNECT", Long.toString(window.start().atStartOfDay(window.zone()).toEpochSecond()),
                            Long.toString(window.end().plusDays(1).atStartOfDay(window.zone()).toEpochSecond())});
            var entries = window.totals().entrySet().stream()
                    .map(total -> new Entry(total.getKey().toEpochDay(), total.getValue())).toList();
            insertAll(connection, entries, "HEALTH_CONNECT");
            insertHours(connection, window.hours(), "HEALTH_CONNECT");
        });
    }

    private static void insertHours(SQLiteDatabase connection, List<HourlySteps> hours, String source) {
        try (var statement = connection.compileStatement("""
                INSERT OR REPLACE INTO hourly_steps
                (day,start_sec,start_nano,end_sec,end_nano,start_offset,end_offset,steps,source)
                VALUES (?,?,?,?,?,?,?,?,?)""")) {
            for (HourlySteps hour : hours) {
                statement.bindLong(1, hour.day());
                statement.bindLong(2, hour.start().toEpochSecond());
                statement.bindLong(3, hour.start().getNano());
                statement.bindLong(4, hour.end().toEpochSecond());
                statement.bindLong(5, hour.end().getNano());
                statement.bindLong(6, hour.start().getOffset().getTotalSeconds());
                statement.bindLong(7, hour.end().getOffset().getTotalSeconds());
                statement.bindLong(8, hour.steps());
                statement.bindString(9, source);
                statement.executeInsert();
            }
        }
    }

    private static DailySteps day(Cursor rows, int column) {
        return new DailySteps(rows.getLong(column), rows.getLong(column + 1),
                rows.getInt(column + 2) != 0);
    }

    private Cursor query(String sql, long firstDay, long lastDay) {
        return database.getReadableDatabase().rawQuery(StepQueries.boundQuery(sql),
                new String[] {Long.toString(firstDay), Long.toString(lastDay)});
    }

    private void write(Consumer<SQLiteDatabase> operation) {
        write(commit -> {
            commit.run();
            return true;
        }, operation);
    }

    private void write(HealthConnectSyncCoordinator.CommitGate gate, Consumer<SQLiteDatabase> operation) {
        var connection = database.getWritableDatabase();
        connection.beginTransactionNonExclusive();
        try {
            operation.accept(connection);
            if (!gate.commit(() -> {
                connection.setTransactionSuccessful();
                connection.endTransaction();
            })) return;
        } finally {
            if (connection.inTransaction()) connection.endTransaction();
        }
        main.execute(() -> revision.set(revision.value() + 1));
    }

    private static void insertAll(SQLiteDatabase connection, List<Entry> entries, String source) {
        try (var statement = connection.compileStatement(
                "INSERT OR REPLACE INTO daily_steps (day, steps, source) VALUES (?, ?, ?)")) {
            for (Entry entry : entries) {
                statement.bindLong(1, entry.day());
                statement.bindLong(2, entry.steps());
                statement.bindString(3, source);
                statement.executeInsert();
            }
        }
    }

    private record Entry(long day, long steps) {}
}
