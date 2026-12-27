package com.campusbus.tracking;

import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.StopLogSource;
import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.TripStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class TrackingDtos {

    private TrackingDtos() {}

    public record GpsPingRequest(
            @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double lat,
            @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double lng
    ) {}

    public record IncidentUpdateRequest(
            @NotNull IncidentFlag incidentFlag,
            @Size(max = 255) String incidentNote
    ) {}

    public record StopStatusResponse(
            Long stopId,
            Long masterStopId,
            String stopName,
            Integer stopOrder,
            Double latitude,
            Double longitude,
            Integer geofenceRadiusM,
            Integer scheduledOffsetMin,
            LocalTime scheduledArrivalTime,
            boolean reached,
            Instant reachedAt,
            StopLogSource source,
            boolean studentStop
    ) {}

    public record TripTrackingResponse(
            Long tripId,
            Long routeId,
            String routeCode,
            String routeName,
            TripDirection direction,
            boolean replacement,
            Long replacedTripId,
            Long busId,
            String busNumber,
            Integer busCapacity,
            boolean showOccupancy,
            Long boardedCount,
            Integer seatsAvailable,
            Long driverId,
            String driverName,
            LocalDate tripDate,
            LocalTime scheduledStartTime,
            TripStatus status,
            SignalStatus signalStatus,
            IncidentFlag incidentFlag,
            String incidentNote,
            Double lastLat,
            Double lastLng,
            Instant lastPingAt,
            Long secondsSinceLastPing,
            Integer lastReachedStopOrder,
            Integer stopsReachedCount,
            Integer totalStops,
            Integer currentDelayMin,
            List<StopStatusResponse> stops
    ) {}

    public record GpsPingResponse(
            Long tripId,
            Double lastLat,
            Double lastLng,
            Instant lastPingAt,
            SignalStatus signalStatus,
            Integer lastReachedStopOrder,
            Integer stopsReachedCount,
            Integer currentDelayMin,
            List<String> autoReachedStopNames
    ) {}

    public record StopReachResponse(
            Long tripId,
            Long stopId,
            String stopName,
            Integer stopOrder,
            StopLogSource source,
            Instant reachedAt,
            Integer lastReachedStopOrder,
            Integer stopsReachedCount,
            Integer currentDelayMin
    ) {}

    public record StudentDailyPassStatus(
            boolean inboundUsed,
            boolean inboundRefunded,
            boolean outboundUsed,
            boolean outboundRefunded
    ) {}

    public record StudentTripTrackingItem(
            boolean eligibleForStudent,
            Integer studentStopOrder,
            Boolean busPassedStudentStop,
            LocalTime estimatedArrivalTime,
            Integer estimatedMinutesToStudentStop,
            TripTrackingResponse trip
    ) {}

    public record StudentLiveTrackingResponse(
            boolean hasAssignedStop,
            Long assignedStopId,
            String assignedStopName,
            StudentDailyPassStatus dailyPass,
            List<StudentTripTrackingItem> myTrips
    ) {}

    public record StudentRouteSearchItem(
            Long routeId,
            String routeCode,
            String routeName,
            TripDirection direction,
            boolean eligibleForStudent,
            List<String> stopNames,
            List<StudentTripTrackingItem> todayTrips
    ) {}

    public record StudentRouteSearchResponse(
            String query,
            Long assignedStopId,
            String assignedStopName,
            List<StudentRouteSearchItem> routes
    ) {}

    public record AdminLiveTripSummary(
            Long tripId,
            Long routeId,
            String routeCode,
            String routeName,
            TripDirection direction,
            boolean replacement,
            Long replacedTripId,
            String busNumber,
            Integer busCapacity,
            long boardedCount,
            String driverName,
            LocalDate tripDate,
            LocalTime scheduledStartTime,
            TripStatus status,
            SignalStatus signalStatus,
            IncidentFlag incidentFlag,
            String incidentNote,
            Double lastLat,
            Double lastLng,
            Instant lastPingAt,
            Long secondsSinceLastPing,
            Integer lastReachedStopOrder,
            Integer stopsReachedCount,
            Integer totalStops,
            Integer currentDelayMin
    ) {}
}