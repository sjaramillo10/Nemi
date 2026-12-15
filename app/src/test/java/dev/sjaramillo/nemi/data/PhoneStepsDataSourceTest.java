package dev.sjaramillo.nemi.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Set;
import org.junit.Test;

public class PhoneStepsDataSourceTest {
    @Test
    public void
            givenExtensionsBelow20OrMissingPlatformFeatures_whenCheckingAccess_thenReportsTheReason() {
        // Given
        var requiredExtension = 20;

        // When
        var serviceMissing = PhoneStepsDataSource.access(false, requiredExtension, true, false);
        var extensionOld = PhoneStepsDataSource.access(true, requiredExtension - 1, true, true);
        var sensorMissing = PhoneStepsDataSource.access(true, requiredExtension, false, false);

        // Then
        assertEquals(PhoneStepsDataSource.Access.Unavailable, serviceMissing);
        assertEquals(PhoneStepsDataSource.Access.UpdateRequired, extensionOld);
        assertEquals(PhoneStepsDataSource.Access.NoStepCounter, sensorMissing);
    }

    @Test
    public void
            givenExtension20AndAStepCounter_whenCheckingAccess_thenRequiresTheStepsPermission() {
        // Given
        int extensionVersion = 20;

        // When
        var beforeGrant = PhoneStepsDataSource.access(true, extensionVersion, true, false);
        var afterGrant = PhoneStepsDataSource.access(true, extensionVersion, true, true);

        // Then
        assertEquals(PhoneStepsDataSource.Access.PermissionRequired, beforeGrant);
        assertEquals(PhoneStepsDataSource.Access.Available, afterGrant);
    }

    @Test
    public void givenAndroid14Through16_whenCheckingCurrentOriginSupport_thenRequiresExtension22() {
        // Given
        var androidVersions = java.util.stream.IntStream.rangeClosed(34, 36).toArray();

        // When
        boolean legacy =
                java.util.Arrays.stream(androidVersions)
                        .anyMatch(version ->
                                PhoneStepsDataSource.supportsCurrentDeviceOrigin(version, 21));
        boolean updated =
                java.util.Arrays.stream(androidVersions)
                        .allMatch(version ->
                                PhoneStepsDataSource.supportsCurrentDeviceOrigin(version, 22));

        // Then
        assertFalse(legacy);
        assertTrue(updated);
    }

    @Test
    public void givenAndroid17OrNewer_whenCheckingCurrentOriginSupport_thenAcceptsThePlatformApi() {
        // Given
        int extensionVersion = 20;

        // When
        var android17 = PhoneStepsDataSource.supportsCurrentDeviceOrigin(37, extensionVersion);
        var newer = PhoneStepsDataSource.supportsCurrentDeviceOrigin(38, extensionVersion);

        // Then
        assertFalse(PhoneStepsDataSource.supportsCurrentDeviceOrigin(36, extensionVersion));
        assertTrue(android17);
        assertTrue(newer);
    }

    @Test
    public void givenACurrentDeviceOrigin_whenBuildingThePhoneFilter_thenBothOriginsAreIncluded() {
        // Given
        var deviceOrigin = "com.android.healthconnect.phone.test";

        // When
        var origins = PhoneStepsDataSource.originPackages(deviceOrigin);

        // Then
        assertEquals(Set.of("android", deviceOrigin), origins);
    }

    @Test
    public void
            givenNoCurrentDeviceOrigin_whenBuildingThePhoneFilter_thenOnlyTheLegacyOriginIsIncluded() {
        // Given
        String deviceOrigin = null;

        // When
        var origins = PhoneStepsDataSource.originPackages(deviceOrigin);

        // Then
        assertEquals(Set.of("android"), origins);
    }

    @Test
    public void
            givenTheLegacyOriginAsTheDeviceOrigin_whenBuildingThePhoneFilter_thenItIsIncludedOnce() {
        // Given
        var deviceOrigin = "android";

        // When
        var origins = PhoneStepsDataSource.originPackages(deviceOrigin);

        // Then
        assertEquals(Set.of("android"), origins);
    }

    @Test
    public void
            givenTransitionDays_whenReadingElapsedHours_thenPreservesOffsetsAndStopsAtLocalMidnight() {
        // Given
        record Transition(String date, String zone, int buckets, long lastMinutes) {}
        var transitions =
                java.util.List.of(
                        new Transition("2026-11-01", "America/Los_Angeles", 25, 60),
                        new Transition("2026-03-08", "America/Los_Angeles", 23, 60),
                        new Transition("2026-10-04", "Australia/Lord_Howe", 24, 30));

        for (var transition : transitions) {
            var zone = java.time.ZoneId.of(transition.zone());
            var date = java.time.LocalDate.parse(transition.date());
            var start = date.atStartOfDay(zone).toInstant();
            var end = date.plusDays(1).atStartOfDay(zone).toInstant();

            // When
            var hours = new java.util.ArrayList<HourlySteps>();
            for (var from = start; from.isBefore(end); from = from.plusSeconds(3600)) {
                hours.add(
                        PhoneStepsDataSource.hourlyBucket(
                                start, end, zone, from, from.plusSeconds(3600), 0L));
            }

            // Then
            assertEquals(transition.buckets(), hours.size());
            var last = hours.get(hours.size() - 1);
            assertEquals(end, last.end().toInstant());
            assertEquals(
                    transition.lastMinutes(),
                    java.time.Duration.between(last.start(), last.end()).toMinutes());
            assertTrue(
                    hours.stream()
                            .allMatch(
                                    hour -> hour.day() == date.toEpochDay() && hour.steps() == 0));
            org.junit.Assert.assertNull(
                    PhoneStepsDataSource.hourlyBucket(
                            start, end, zone, end, end.plusSeconds(3600), 1L));
            org.junit.Assert.assertNull(
                    PhoneStepsDataSource.hourlyBucket(
                            start, end, zone, start, start.plusSeconds(3600), null));
        }
    }
}
