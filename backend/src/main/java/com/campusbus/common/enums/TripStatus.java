package com.campusbus.common.enums;

public enum TripStatus {
    SCHEDULED,
    BOARDING,
    IN_TRANSIT,
    COMPLETED,
    CANCELLED;

    public boolean canTransitionTo(TripStatus target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case SCHEDULED -> target == BOARDING || target == CANCELLED;
            case BOARDING -> target == IN_TRANSIT || target == CANCELLED;
            case IN_TRANSIT -> target == COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}