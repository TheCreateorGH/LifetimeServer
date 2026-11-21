package com.tyct.lifetimeserverplugin.manager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RestrictionsEmergencyDistanceTest {
    @Test
    void stationaryPlayerIsNotApproaching() {
        assertFalse(EmergencyDistancePolicy.isApproaching(
                0.0, 0.0,
                0.0, 0.0,
                5.0, 0.0));
    }

    @Test
    void playerMovingTowardOtherIsApproaching() {
        assertTrue(EmergencyDistancePolicy.isApproaching(
                0.0, 0.0,
                1.0, 0.0,
                5.0, 0.0));
    }

    @Test
    void playerMovingAwayFromOtherIsNotApproaching() {
        assertFalse(EmergencyDistancePolicy.isApproaching(
                1.0, 0.0,
                0.0, 0.0,
                5.0, 0.0));
    }

    @Test
    void perpendicularMovementIsNotApproaching() {
        assertFalse(EmergencyDistancePolicy.isApproaching(
                0.0, 0.0,
                0.0, 1.0,
                5.0, 0.0));
    }
}
