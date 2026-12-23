package com.campusbus.admin;

import com.campusbus.common.enums.AnnouncementPriority;
import com.campusbus.common.enums.BoardingMethod;
import com.campusbus.common.enums.BusStatus;
import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.enums.UserRole;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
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

    // --- Users (Students & Drivers) ---
    public record CreateStudentRequest(
            @NotBlank @Size(max = 40) String loginId,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            String password,
            Long routeId,
            Long stopId
    ) {}

    public record UpdateStudentRequest(
            @Size(max = 120) String fullName,
            @Email @Size(max = 160) String email,
            Long routeId,
            Long stopId,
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
            Long routeId,
            String routeCode,
            String routeName,
            Long stopId,
            String stopName,
            Integer stopOrder,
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

    // --- Routes & Stops ---
    public record StopInputRequest(
            @NotBlank @Size(max = 120) String stopName,
            @NotNull @Min(1) Integer stopOrder,
            @NotNull Double latitude,
            @NotNull Double longitude,
            @Min(10) Integer geofenceRadiusM,
            @NotNull @Min(0) Integer scheduledOffsetMin
    ) {}

    public record CreateRouteRequest(
            @NotBlank @Size(max = 30) String routeCode,
            @NotBlank @Size(max = 120) String routeName,
            @JsonAlias("isActive") Boolean active,
            @Valid List<StopInputRequest> stops
    ) {}

    public record UpdateRouteRequest(
            @Size(max = 120) String routeName,
            @JsonAlias("isActive") Boolean active
    ) {}

    public record StopResponse(
            Long id,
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
            boolean active,
            List<StopResponse> stops
    ) {}

    // --- Trips & Boarding Audit ---
    public record CreateTripRequest(
            @NotNull Long routeId,
            @NotNull Long busId,
            @NotNull Long driverId,
            @NotNull LocalDate tripDate,
            @NotNull LocalTime scheduledStartTime
    ) {}

    public record TripResponse(
            Long id,
            Long routeId,
            String routeCode,
            String routeName,
            Long busId,
            String busNumber,
            Integer busCapacity,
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

    public record BoardingAuditItemResponse(
            Long id,
            Long studentId,
            String studentLoginId,
            String studentName,
            BoardingMethod method,
            String overrideReason,
            Instant boardedAt
    ) {}

    public record TripBoardingsResponse(
            Long tripId,
            String routeCode,
            String busNumber,
            Integer busCapacity,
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
    public record StudentHomeResponse(
            UserSummaryResponse student,
            RouteResponse assignedRoute,
            StopResponse assignedStop,
            TripResponse activeTrip,
            List<TripResponse> todayTrips,
            List<AnnouncementResponse> announcements
    ) {}
}