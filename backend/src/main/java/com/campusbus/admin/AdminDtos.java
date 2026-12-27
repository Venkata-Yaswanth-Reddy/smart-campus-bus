package com.campusbus.admin;

import com.campusbus.common.enums.AnnouncementPriority;
import com.campusbus.common.enums.BoardingMethod;
import com.campusbus.common.enums.BusStatus;
import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.enums.UserRole;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class AdminDtos {

    private AdminDtos() {}

    public record MessageResponse(String message) {}

    // --- Master Stops ---
    public record CreateMasterStopRequest(
            @NotBlank @Size(max = 120) String stopName,
            @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
            @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
            @Min(10) Integer defaultGeofenceRadiusM
    ) {}

    public record UpdateMasterStopRequest(
            @Size(max = 120) String stopName,
            @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
            @Min(10) Integer defaultGeofenceRadiusM,
            @JsonAlias("isActive") Boolean active
    ) {}

    public record MasterStopResponse(
            Long id,
            String stopName,
            Double latitude,
            Double longitude,
            Integer defaultGeofenceRadiusM,
            boolean active
    ) {}

    // --- Users (Students & Drivers) ---
    public record CreateStudentRequest(
            @NotBlank @Size(max = 40) String loginId,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            String password,
            Long stopId
    ) {}

    public record UpdateStudentRequest(
            @Size(max = 120) String fullName,
            @Email @Size(max = 160) String email,
            Long stopId,
            Boolean clearStop,
            @JsonAlias("isActive") Boolean active
    ) {}

    public record CreateDriverRequest(
            @NotBlank @Size(max = 40) String loginId,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            String password
    ) {}

    public record UpdateDriverRequest(
            @Size(max = 120) String fullName,
            @Email @Size(max = 160) String email,
            @JsonAlias("isActive") Boolean active
    ) {}

    public record UserSummaryResponse(
            Long id,
            String loginId,
            String fullName,
            String email,
            UserRole role,
            boolean active,
            Long stopId,
            String stopName,
            Instant createdAt
    ) {}

    public record CsvImportError(int rowNumber, String loginId, String reason) {}

    public record CsvImportResponse(
            int totalRows,
            int importedCount,
            int skippedCount,
            String defaultPassword,
            List<CsvImportError> errors
    ) {}

    // --- Buses ---
    public record CreateBusRequest(
            @NotBlank @Size(max = 30) String busNumber,
            @NotNull @Min(1) Integer capacity,
            BusStatus status
    ) {}

    public record UpdateBusRequest(
            @Size(max = 30) String busNumber,
            @Min(1) Integer capacity,
            BusStatus status
    ) {}

    public record BusResponse(Long id, String busNumber, Integer capacity, BusStatus status) {}

    // --- Directional Routes & Route Stops ---
    public record RouteStopInputRequest(
            @NotNull Long stopId,
            @NotNull @Min(1) Integer stopOrder,
            @Min(10) Integer geofenceRadiusM,
            @NotNull @Min(0) Integer scheduledOffsetMin
    ) {}

    public record CreateRouteRequest(
            @NotBlank @Size(max = 30) String routeCode,
            @NotBlank @Size(max = 120) String routeName,
            @NotNull TripDirection direction,
            @JsonAlias("isActive") Boolean active,
            @Valid List<RouteStopInputRequest> stops
    ) {}

    public record UpdateRouteRequest(
            @Size(max = 120) String routeName,
            TripDirection direction,
            @JsonAlias("isActive") Boolean active
    ) {}

    public record StopResponse(
            Long id,
            Long stopId,
            String stopName,
            Integer stopOrder,
            Double latitude,
            Double longitude,
            Integer geofenceRadiusM,
            Integer scheduledOffsetMin
    ) {}

    public record RouteResponse(
            Long id,
            String routeCode,
            String routeName,
            TripDirection direction,
            boolean active,
            List<StopResponse> stops
    ) {}

    // --- Trips, Cancel/Replace & Boarding Audit ---
    public record CreateTripRequest(
            @NotNull Long routeId,
            @NotNull Long busId,
            @NotNull Long driverId,
            @NotNull LocalDate tripDate,
            @NotNull LocalTime scheduledStartTime
    ) {}

    public record CancelTripRequest(
            @Size(max = 160) String reason
    ) {}

    public record ReplaceTripRequest(
            @NotNull Long busId,
            @NotNull Long driverId,
            LocalTime scheduledStartTime,
            @Size(max = 160) String cancelReason
    ) {}

    public record TripResponse(
            Long id,
            Long routeId,
            String routeCode,
            String routeName,
            TripDirection direction,
            boolean replacement,
            Long replacedTripId,
            Long busId,
            String busNumber,
            Integer busCapacity,
            long boardedCount,
            Long driverId,
            String driverLoginId,
            String driverName,
            LocalDate tripDate,
            LocalTime scheduledStartTime,
            TripStatus status,
            SignalStatus signalStatus,
            IncidentFlag incidentFlag,
            String incidentNote,
            Integer lastReachedStopOrder,
            Integer currentDelayMin
    ) {}

    public record CancelTripResponse(
            TripResponse trip,
            int refundedBoardingCount,
            String message
    ) {}

    public record ReplaceTripResponse(
            TripResponse cancelledTrip,
            TripResponse replacementTrip,
            int refundedBoardingCount,
            String message
    ) {}

    public record BoardingAuditItemResponse(
            Long id,
            Long studentId,
            String studentLoginId,
            String studentName,
            BoardingMethod method,
            String overrideReason,
            Instant boardedAt,
            boolean voided,
            Instant voidedAt,
            String voidReason
    ) {}

    public record TripBoardingsResponse(
            Long tripId,
            String routeCode,
            TripDirection direction,
            String busNumber,
            Integer busCapacity,
            int activeBoarded,
            int voidedCount,
            int totalBoarded,
            long manualOverrideCount,
            List<BoardingAuditItemResponse> boardings
    ) {}

    // --- Announcements ---
    public record CreateAnnouncementRequest(
            @NotBlank @Size(max = 160) String title,
            @NotBlank String body,
            Long routeId,
            AnnouncementPriority priority,
            Instant expiresAt
    ) {}

    public record AnnouncementResponse(
            Long id,
            String title,
            String body,
            Long routeId,
            String routeCode,
            String routeName,
            AnnouncementPriority priority,
            String createdByName,
            Instant createdAt,
            Instant expiresAt
    ) {}

    // --- Student Home ---
    public record DailyPassStatus(
            boolean inboundUsed,
            boolean inboundRefunded,
            boolean outboundUsed,
            boolean outboundRefunded
    ) {}

    public record StudentHomeTripSummary(
            Long id,
            Long routeId,
            String routeCode,
            String routeName,
            TripDirection direction,
            boolean replacement,
            Long replacedTripId,
            String busNumber,
            Integer busCapacity,
            boolean showOccupancy,
            Long boardedCount,
            String driverName,
            LocalDate tripDate,
            LocalTime scheduledStartTime,
            TripStatus status,
            SignalStatus signalStatus,
            IncidentFlag incidentFlag,
            String incidentNote,
            Integer currentDelayMin
    ) {}

    public record StudentHomeResponse(
            UserSummaryResponse student,
            MasterStopResponse assignedStop,
            DailyPassStatus dailyPass,
            List<RouteResponse> eligibleRoutes,
            List<StudentHomeTripSummary> todayTrips,
            List<AnnouncementResponse> announcements
    ) {}
}