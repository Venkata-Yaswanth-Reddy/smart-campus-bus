package com.campusbus.tracking;

import com.campusbus.common.AuthenticatedUser;
import com.campusbus.tracking.TrackingDtos.*;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/driver/trips/{tripId}")
public class DriverTrackingController {

    private final TrackingService trackingService;

    public DriverTrackingController(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    @GetMapping("/tracking")
    public TripTrackingResponse getTracking(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId
    ) {
        return trackingService.getDriverTripTracking(currentUser.userId(), tripId);
    }

    @PostMapping("/gps-ping")
    public GpsPingResponse sendGpsPing(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId,
            @Valid @RequestBody GpsPingRequest request
    ) {
        return trackingService.recordGpsPing(currentUser.userId(), tripId, request);
    }

    @PostMapping("/stops/{stopId}/reach")
    public StopReachResponse markStopReached(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId,
            @PathVariable Long stopId
    ) {
        return trackingService.markStopReachedManual(currentUser.userId(), tripId, stopId);
    }

    @PatchMapping("/incident")
    public TripTrackingResponse updateIncident(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId,
            @Valid @RequestBody IncidentUpdateRequest request
    ) {
        return trackingService.updateIncident(currentUser.userId(), tripId, request);
    }
}