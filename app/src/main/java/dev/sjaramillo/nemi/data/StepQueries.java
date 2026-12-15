package dev.sjaramillo.nemi.data;

final class StepQueries {
    private StepQueries() {}

    static final String CREATE_DAILY_STEPS =
            "CREATE TABLE IF NOT EXISTS daily_steps (day INTEGER NOT NULL, steps INTEGER NOT NULL, "
                    + "source TEXT NOT NULL, PRIMARY KEY (day, source))";

    static final String CREATE_HOURLY_STEPS =
            """
            CREATE TABLE hourly_steps (
                day INTEGER NOT NULL, start_sec INTEGER NOT NULL, start_nano INTEGER NOT NULL,
                end_sec INTEGER NOT NULL, end_nano INTEGER NOT NULL,
                start_offset INTEGER NOT NULL, end_offset INTEGER NOT NULL,
                steps INTEGER NOT NULL, source TEXT NOT NULL,
                PRIMARY KEY (source, start_sec, start_nano, end_sec, end_nano))
            """;
    static final String INDEX_HOURS =
            "CREATE INDEX hourly_day ON hourly_steps(day, start_sec, start_nano)";
    static final String LIVE_HOURS_IN_WINDOW =
            "source = 'HEALTH_CONNECT' AND (end_sec,end_nano) > (?,0) AND start_sec < ?";
    static final String INSERT_HOUR =
            """
            INSERT OR REPLACE INTO hourly_steps
            (day,start_sec,start_nano,end_sec,end_nano,start_offset,end_offset,steps,source)
            SELECT ?1,?2,?3,?4,?5,?6,?7,?8,?9
            """;
    // Accepted backup intervals are disjoint. Only the last interval starting before
    // the candidate ends can conflict. Exact matches can update counts and offsets.
    static final String IMPORT_HOUR =
            INSERT_HOUR
                    + """
                    WHERE COALESCE((
                        SELECT (end_sec,end_nano) <= (?2,?3)
                            OR (start_sec,start_nano,end_sec,end_nano) = (?2,?3,?4,?5)
                        FROM hourly_steps WHERE source = 'BACKUP' AND (start_sec,start_nano) < (?4,?5)
                        ORDER BY start_sec DESC, start_nano DESC LIMIT 1
                    ), 1)
                    """;

    static final String RESOLVED_HOURS =
            """
            SELECT start_sec, start_nano, end_sec, end_nano, start_offset, end_offset, steps, source = 'BACKUP'
            FROM hourly_steps h WHERE day BETWEEN :firstDay AND :lastDay
            AND (source = 'HEALTH_CONNECT' OR COALESCE((
                SELECT (live.end_sec, live.end_nano) <= (h.start_sec, h.start_nano)
                FROM hourly_steps live WHERE live.source = 'HEALTH_CONNECT'
                AND (live.start_sec, live.start_nano) < (h.end_sec, h.end_nano)
                ORDER BY live.start_sec DESC, live.start_nano DESC LIMIT 1
            ), 1)) ORDER BY day, start_sec, start_nano, end_sec, end_nano
            """;

    private static final String RESOLVED_DAYS =
            """
            SELECT entry.day, entry.steps, entry.source = 'BACKUP' AS fromBackup
            FROM daily_steps AS entry
            WHERE entry.day BETWEEN :firstDay AND :lastDay
            AND (entry.source = 'HEALTH_CONNECT' OR NOT EXISTS (
                SELECT 1 FROM daily_steps AS preferred
                WHERE preferred.day = entry.day AND preferred.source = 'HEALTH_CONNECT'
            ))
            """;

    static final String RESOLVED_DAYS_IN_ORDER = RESOLVED_DAYS + " ORDER BY entry.day";

    // Sum the 32-bit halves separately to preserve long arithmetic for very large CSV totals.
    static final String RESOLVED_STEP_STATS =
            """
            WITH resolved AS (%s),
                 best AS (SELECT * FROM resolved ORDER BY steps DESC, day LIMIT 1)
            SELECT ((totals.high + (totals.low >> 32)) << 32) | (totals.low & 4294967295) AS lifetimeSteps,
                   best.day AS best_day, best.steps AS best_steps, best.fromBackup AS best_fromBackup
            FROM (
                SELECT COALESCE(SUM(steps >> 32), 0) AS high, COALESCE(SUM(steps & 4294967295), 0) AS low
                FROM resolved
            ) AS totals
            LEFT JOIN best ON 1 = 1
            """
                    .formatted(RESOLVED_DAYS);

    static String boundQuery(String query) {
        return query.replace(":firstDay", "?").replace(":lastDay", "?");
    }
}
