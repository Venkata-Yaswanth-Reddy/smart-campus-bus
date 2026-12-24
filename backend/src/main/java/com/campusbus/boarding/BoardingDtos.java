package com.campusbus.boarding;

import com.campusbus.common.enums.BoardingMethod;
import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class BoardingDtos {

    private BoardingDtos() {}

    public record UpdateTripStateRequest(@NotNull TripStatus status) {}

    public record DriverTripResponse(
            Long id,
            Long routeId,
            String routeCode,
            String routeName,
            Long busId,
            String busNumber,
            Integer busCapacity,
            LocalDate tripDate,
            LocalTime scheduledStartTime,
            TripStatus status,
            SignalStatus signalStatus,
            IncidentFlag incidentFlag,
            String incidentNote,
            Integer lastReachedStopOrder,
            Integer currentDelayMin,
            long boardedCount
    ) {}

    public record QrTokenResponse(
            Long tripId,
            String payload,
            long window,
            long expiresInSeconds
    ) {}

    public record BoardingItemResponse(
            Long id,
            Long studentId,
            String studentLoginId,
            String studentName,
            BoardingMethod method,
            String overrideReason,
            Instant boardedAt
    ) {}

    public record BoardingFeedResponse(
            Long tripId,
            TripStatus status,
            long boardedCount,
            Integer busCapacity,
            List<BoardingItemResponse> recentBoardings
    ) {}

    public record StudentLookupResponse(
            Long studentId,
            String loginId,
            String fullName,
            String assignedRouteCode,
            String assignedRouteName,
            String assignedStopName,
            Integer assignedStopOrder,
            boolean eligible,
            String reason
    ) {}

    public record ManualBoardRequest(
            @NotNull Long studentId,
            @NotBlank @Size(max = 120) String overrideReason
    ) {}

    public record ScanQrRequest(@NotBlank String qrPayload) {}

    public record BoardingConfirmationResponse(
            Long boardingId,
            Long tripId,
            String routeCode,
            String busNumber,
            Long studentId,
            String studentLoginId,
            String studentName,
            BoardingMethod method,
            String overrideReason,
            Instant boardedAt,
            long boardedCount,
            Integer busCapacity,
            String message
    ) {}
}