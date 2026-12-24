package com.campusbus.boarding;

import com.campusbus.boarding.BoardingDtos.*;
import com.campusbus.common.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/driver/trips")
public class DriverBoardingController {

    private final BoardingService boardingService;

    public DriverBoardingController(BoardingService boardingService) {
        this.boardingService = boardingService;
    }

    @GetMapping("/today")
    public List<DriverTripResponse> getTodayTrips(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return boardingService.getDriverTodayTrips(currentUser.userId());
    }

    @PatchMapping("/{tripId}/state")
    public DriverTripResponse updateTripState(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId,
            @Valid @RequestBody UpdateTripStateRequest request
    ) {
        return boardingService.updateTripState(currentUser.userId(), tripId, request.status());
    }

    @GetMapping("/{tripId}/qr-token")
    public QrTokenResponse getQrToken(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId
    ) {
        return boardingService.getQrToken(currentUser.userId(), tripId);
    }

    @GetMapping("/{tripId}/boarding-feed")
    public BoardingFeedResponse getBoardingFeed(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId
    ) {
        return boardingService.getBoardingFeed(currentUser.userId(), tripId);
    }

    @GetMapping("/{tripId}/lookup")
    public StudentLookupResponse lookupStudent(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId,
            @RequestParam String regNo
    ) {
        return boardingService.lookupStudentForTrip(currentUser.userId(), tripId, regNo);
    }

    @PostMapping("/{tripId}/manual-board")
    @ResponseStatus(HttpStatus.CREATED)
    public BoardingConfirmationResponse manualBoard(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long tripId,
            @Valid @RequestBody ManualBoardRequest request
    ) {
        return boardingService.manualBoard(currentUser.userId(), tripId, request);
    }
}