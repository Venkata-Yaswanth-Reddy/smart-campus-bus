package com.campusbus.boarding;

import com.campusbus.boarding.BoardingDtos.BoardingConfirmationResponse;
import com.campusbus.boarding.BoardingDtos.ScanQrRequest;
import com.campusbus.common.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/student/board")
public class StudentBoardingController {

    private final BoardingService boardingService;

    public StudentBoardingController(BoardingService boardingService) {
        this.boardingService = boardingService;
    }

    @PostMapping("/scan")
    @ResponseStatus(HttpStatus.CREATED)
    public BoardingConfirmationResponse scanQr(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody ScanQrRequest request
    ) {
        return boardingService.scanQr(currentUser.userId(), request.qrPayload());
    }
}