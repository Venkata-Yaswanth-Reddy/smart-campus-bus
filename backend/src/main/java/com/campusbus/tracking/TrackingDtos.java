package com.campusbus.tracking;

import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.StopLogSource;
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
            Long busId,
            String busNumber,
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
            Integer currentDelayMin
    ) {}

    public record StudentLiveTrackingResponse(
            boolean hasRoute,
            String assignedRouteCode,
            String assignedRouteName,
            Long assignedStopId,
            String assignedStopName,
            Integer assignedStopOrder,
            TripTrackingResponse activeTrip,
            Boolean busPassedStudentStop,
            LocalTime estimatedArrivalTime,
            Integer estimatedMinutesToStudentStop
    ) {}

    public record AdminLiveTripSummary(
            Long tripId,
            Long routeId,
            String routeCode,
            String routeName,
            String busNumber,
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