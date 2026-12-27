package com.campusbus.tracking;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoUtilsTest {

    @Test
    void sameCoordinatesReturnZeroDistance() {
        double d = GeoUtils.haversineMeters(16.4997, 80.6561, 16.4997, 80.6561);
        assertEquals(0.0, d, 0.001);
    }

    @Test
    void pointInsideGeofenceMeasuresUnder150Meters() {
        // ~55m north of Benz Circle
        double d = GeoUtils.haversineMeters(16.4997, 80.6561, 16.5002, 80.6561);
        assertTrue(d > 40.0 && d < 70.0, "Expected ~55m, got " + d);
    }

    @Test
    void distantStopMeasuresOutsideGeofence() {
        double d = GeoUtils.haversineMeters(16.4997, 80.6561, 16.4307, 80.5681);
        assertTrue(d > 10_000.0 && d < 14_000.0, "Expected ~12km, got " + d);
    }
}