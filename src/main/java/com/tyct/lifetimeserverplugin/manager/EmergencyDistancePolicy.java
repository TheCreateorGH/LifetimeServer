package com.tyct.lifetimeserverplugin.manager;

final class EmergencyDistancePolicy {
    private EmergencyDistancePolicy() {
    }

    static boolean isApproaching(
            double previousX, double previousZ,
            double currentX, double currentZ,
            double otherX, double otherZ) {
        double movementX = currentX - previousX;
        double movementZ = currentZ - previousZ;
        double towardOtherX = otherX - currentX;
        double towardOtherZ = otherZ - currentZ;

        double movementLengthSquared = movementX * movementX + movementZ * movementZ;
        double towardLengthSquared = towardOtherX * towardOtherX + towardOtherZ * towardOtherZ;
        if (movementLengthSquared < 0.0001 || towardLengthSquared < 0.0001) {
            return false;
        }

        double dot = movementX * towardOtherX + movementZ * towardOtherZ;
        double product = Math.sqrt(movementLengthSquared * towardLengthSquared);
        return dot / product > 0.05;
    }
}
