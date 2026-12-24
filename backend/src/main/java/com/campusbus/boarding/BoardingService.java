package com.campusbus.boarding;

import com.campusbus.boarding.BoardingDtos.*;
import com.campusbus.boarding.QrTokenService.GeneratedQr;
import com.campusbus.boarding.QrTokenService.ParsedQr;
import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Trip;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.BoardingMethod;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.enums.UserRole;
import com.campusbus.common.exception.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class BoardingService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final BoardingTripRepository tripRepository;
    private final BoardingUserRepository userRepository;
    private final BoardingLogRepository boardingLogRepository;
    private final QrTokenService qrTokenService;

    public BoardingService(
            BoardingTripRepository tripRepository,
            BoardingUserRepository userRepository,
            BoardingLogRepository boardingLogRepository,
            QrTokenService qrTokenService
    ) {
        this.tripRepository = tripRepository;
        this.userRepository = userRepository;
        this.boardingLogRepository = boardingLogRepository;
        this.qrTokenService = qrTokenService;
    }

    @Transactional(readOnly = true)
    public List<DriverTripResponse> getDriverTodayTrips(Long driverId) {
        LocalDate today = LocalDate.now(IST);
        return tripRepository.findDriverTripsForDate(driverId, today).stream()
                .map(t -> toDriverTripResponse(t, boardingLogRepository.countByTripId(t.getId())))
                .toList();
    }

    @Transactional
    public DriverTripResponse updateTripState(Long driverId, Long tripId, TripStatus targetStatus) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        if (!trip.getStatus().canTransitionTo(targetStatus)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_TRIP_TRANSITION",
                    "Cannot transition trip from " + trip.getStatus() + " to " + targetStatus + "."
            );
        }
        trip.setStatus(targetStatus);
        Trip saved = tripRepository.save(trip);
        return toDriverTripResponse(saved, boardingLogRepository.countByTripId(saved.getId()));
    }

    @Transactional(readOnly = true)
    public QrTokenResponse getQrToken(Long driverId, Long tripId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureTripIsBoarding(trip);
        GeneratedQr qr = qrTokenService.generateToken(trip.getId(), trip.getQrSecret());
        return new QrTokenResponse(trip.getId(), qr.payload(), qr.window(), qr.expiresInSeconds());
    }

    @Transactional(readOnly = true)
    public BoardingFeedResponse getBoardingFeed(Long driverId, Long tripId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        List<BoardingItemResponse> items = boardingLogRepository
                .findByTripIdWithStudentOrderByBoardedAtDesc(tripId)
                .stream()
                .map(BoardingService::toBoardingItem)
                .toList();

        return new BoardingFeedResponse(
                trip.getId(),
                trip.getStatus(),
                items.size(),
                trip.getBus().getCapacity(),
                items
        );
    }

    @Transactional(readOnly = true)
    public StudentLookupResponse lookupStudentForTrip(Long driverId, Long tripId, String regNo) {
        if (regNo == null || regNo.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REG_NO_REQUIRED", "Enter a student registration number.");
        }

        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureTripIsBoarding(trip);

        User student = userRepository
                .findByLoginIdAndRoleWithRouteAndStop(regNo.trim(), UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "No student found with registration number: " + regNo.trim()));

        Route studentRoute = student.getAssignedRoute();
        RouteStop studentStop = student.getAssignedStop();
        long boardedCount = boardingLogRepository.countByTripId(tripId);

        boolean eligible = true;
        String reason = "Eligible for boarding. Check physical ID card before confirming.";

        if (!student.isActive()) {
            eligible = false;
            reason = "Student account is inactive.";
        } else if (studentRoute == null) {
            eligible = false;
            reason = "Student is not assigned to any bus route.";
        } else if (!studentRoute.getId().equals(trip.getRoute().getId())) {
            eligible = false;
            reason = "Route mismatch: student is assigned to " + studentRoute.getRouteCode()
                    + ", not " + trip.getRoute().getRouteCode() + ".";
        } else if (boardingLogRepository.existsByTripIdAndStudentId(tripId, student.getId())) {
            eligible = false;
            reason = "Student has already boarded this trip.";
        } else if (boardedCount >= trip.getBus().getCapacity()) {
            eligible = false;
            reason = "Bus capacity (" + trip.getBus().getCapacity() + ") is already full.";
        }

        return new StudentLookupResponse(
                student.getId(),
                student.getLoginId(),
                student.getFullName(),
                studentRoute != null ? studentRoute.getRouteCode() : null,
                studentRoute != null ? studentRoute.getRouteName() : null,
                studentStop != null ? studentStop.getStopName() : null,
                studentStop != null ? studentStop.getStopOrder() : null,
                eligible,
                reason
        );
    }

    @Transactional
    public BoardingConfirmationResponse manualBoard(Long driverId, Long tripId, ManualBoardRequest req) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureTripIsBoarding(trip);

        User student = userRepository.findByIdWithRouteAndStop(req.studentId())
                .filter(u -> u.getRole() == UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Student not found."));

        validateStudentEligibilityOrThrow(trip, student);

        return persistBoarding(trip, student, BoardingMethod.MANUAL_ID_CHECK, req.overrideReason().trim());
    }

    @Transactional
    public BoardingConfirmationResponse scanQr(Long studentUserId, String qrPayload) {
        ParsedQr parsed = qrTokenService.parsePayload(qrPayload);

        Trip trip = tripRepository.findByIdWithDetails(parsed.tripId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRIP_NOT_FOUND", "Trip not found."));

        ensureTripIsBoarding(trip);
        qrTokenService.validateToken(parsed, trip.getQrSecret());

        User student = userRepository.findByIdWithRouteAndStop(studentUserId)
                .filter(u -> u.getRole() == UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Student account not found."));

        validateStudentEligibilityOrThrow(trip, student);

        return persistBoarding(trip, student, BoardingMethod.QR_SCAN, null);
    }

    private Trip loadOwnedTrip(Long driverId, Long tripId) {
        Trip trip = tripRepository.findByIdWithDetails(tripId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRIP_NOT_FOUND", "Trip not found."));
        if (!trip.getDriver().getId().equals(driverId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_ASSIGNED_DRIVER",
                    "You are not the assigned driver for this trip.");
        }
        return trip;
    }

    private static void ensureTripIsBoarding(Trip trip) {
        if (trip.getStatus() != TripStatus.BOARDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TRIP_NOT_BOARDING",
                    "Boarding is only allowed while trip status is BOARDING (current: " + trip.getStatus() + ").");
        }
    }

    private void validateStudentEligibilityOrThrow(Trip trip, User student) {
        if (!student.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "STUDENT_INACTIVE", "Student account is inactive.");
        }
        if (student.getAssignedRoute() == null
                || !student.getAssignedRoute().getId().equals(trip.getRoute().getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ROUTE_MISMATCH",
                    "You are not assigned to route " + trip.getRoute().getRouteCode() + ".");
        }
        if (boardingLogRepository.existsByTripIdAndStudentId(trip.getId(), student.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_BOARDED",
                    "Student has already boarded this trip.");
        }
        long boardedCount = boardingLogRepository.countByTripId(trip.getId());
        if (boardedCount >= trip.getBus().getCapacity()) {
            throw new ApiException(HttpStatus.CONFLICT, "BUS_FULL",
                    "Bus capacity (" + trip.getBus().getCapacity() + ") has been reached.");
        }
    }

    private BoardingConfirmationResponse persistBoarding(
            Trip trip,
            User student,
            BoardingMethod method,
            String overrideReason
    ) {
        BoardingLog log = new BoardingLog();
        log.setTrip(trip);
        log.setStudent(student);
        log.setMethod(method);
        log.setOverrideReason(overrideReason);

        BoardingLog saved;
        try {
            saved = boardingLogRepository.saveAndFlush(log);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_BOARDED",
                    "Student has already boarded this trip.");
        }

        long updatedCount = boardingLogRepository.countByTripId(trip.getId());
        String msg = method == BoardingMethod.QR_SCAN
                ? "Boarding confirmed via QR scan."
                : "Manual boarding recorded for " + student.getFullName() + ".";

        return new BoardingConfirmationResponse(
                saved.getId(),
                trip.getId(),
                trip.getRoute().getRouteCode(),
                trip.getBus().getBusNumber(),
                student.getId(),
                student.getLoginId(),
                student.getFullName(),
                saved.getMethod(),
                saved.getOverrideReason(),
                saved.getBoardedAt(),
                updatedCount,
                trip.getBus().getCapacity(),
                msg
        );
    }

    private static DriverTripResponse toDriverTripResponse(Trip t, long boardedCount) {
        return new DriverTripResponse(
                t.getId(),
                t.getRoute().getId(),
                t.getRoute().getRouteCode(),
                t.getRoute().getRouteName(),
                t.getBus().getId(),
                t.getBus().getBusNumber(),
                t.getBus().getCapacity(),
                t.getTripDate(),
                t.getScheduledStartTime(),
                t.getStatus(),
                t.getSignalStatus(),
                t.getIncidentFlag(),
                t.getIncidentNote(),
                t.getLastReachedStopOrder(),
                t.getCurrentDelayMin(),
                boardedCount
        );
    }

    private static BoardingItemResponse toBoardingItem(BoardingLog b) {
        return new BoardingItemResponse(
                b.getId(),
                b.getStudent().getId(),
                b.getStudent().getLoginId(),
                b.getStudent().getFullName(),
                b.getMethod(),
                b.getOverrideReason(),
                b.getBoardedAt()
        );
    }
}