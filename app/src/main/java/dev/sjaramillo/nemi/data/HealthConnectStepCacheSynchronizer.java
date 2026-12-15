package dev.sjaramillo.nemi.data;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

final class HealthConnectStepCacheSynchronizer {
    interface Reader {
        CompletableFuture<Window> read(LocalDate start, LocalDate end, ZoneId zone);
    }

    private final Supplier<ZonedDateTime> clock;
    private final Reader reader;

    HealthConnectStepCacheSynchronizer(Supplier<ZonedDateTime> clock, Reader reader) {
        this.clock = clock;
        this.reader = reader;
    }

    CompletableFuture<Window> readWindow() {
        var now = clock.get();
        var end = now.toLocalDate();
        return reader.read(end.minusDays(29), end, now.getZone());
    }

    record Window(
            LocalDate start,
            LocalDate end,
            ZoneId zone,
            Map<LocalDate, Long> totals,
            List<HourlySteps> hours) {}
}
