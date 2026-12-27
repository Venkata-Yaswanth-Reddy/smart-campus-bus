package com.campusbus.boarding;

import com.campusbus.boarding.BoardingDtos.*;
import com.campusbus.boarding.QrTokenService.GeneratedQr;
import com.campusbus.boarding.QrTokenService.ParsedQr;
import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Stop;
import com.campusbus.common.entity.Trip;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.BoardingMethod;
import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.enums.UserRole;
import com.campusbus.common.exception.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class BoardingService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final BoardingTripRepository tripRepository;
    private final BoardingUserRepository userRepository;
    private final BoardingLogRepository boardingLogRepository;
    private final BoardingRouteStopRepository routeStopRepository;
    private final QrTokenService qrTokenService;

    public BoardingService(
            BoardingTripRepository tripRepository,
            BoardingUserRepository userRepository,
            BoardingLogRepository boardingLogRepository,
            BoardingRouteStopRepository routeStopRepository,
            QrTokenService qrTokenService
    ) {
        this.tripRepository = tripRepository;
        this.userRepository = userRepository;
        this.boardingLogRepository = boardingLogRepository;
        this.routeStopRepository = routeStopRepository;
        this.qrTokenService = qrTokenService;
    }

    @Transactional(readOnly = true)
    public List<DriverTripResponse> getDriverTodayTrips(Long driverId) {
        LocalDate today = LocalDate.now(IST);
        List<Trip> trips = tripRepository.findDriverTripsForDate(driverId, today);
        Map<Long, Long> counts = loadActiveBoardedCounts(trips);
        return trips.stream()
                .map(t -> toDriverTripResponse(t, counts.getOrDefault(t.getId(), 0L)))
                .toList();
    }

    @Transactional
    public DriverTripResponse updateTripState(Long driverId, Long tripId, TripStatus targetStatus) {
        if (targetStatus == TripStatus.CANCELLED) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ADMIN_ONLY_CANCEL",
                    "Only transport admin can cancel trips. Report an incident if the bus cannot continue."
            );
        }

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
        return toDriverTripResponse(saved, boardingLogRepository.countByTripIdAndVoidedFalse(saved.getId()));
    }

    @Transactional(readOnly = true)
    public QrTokenResponse getQrToken(Long driverId, Long tripId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureBoardingOpen(trip);
        GeneratedQr qr = qrTokenService.generateToken(trip.getId(), trip.getQrSecret());
        return new QrTokenResponse(trip.getId(), qr.payload(), qr.window(), qr.expiresInSeconds());
    }

    @Transactional(readOnly = true)
    public BoardingFeedResponse getBoardingFeed(Long driverId, Long tripId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        List<BoardingLog> logs = boardingLogRepository.findByTripIdWithStudentOrderByBoardedAtDesc(tripId);
        long activeCount = logs.stream().filter(b -> !b.isVoided()).count();
        List<BoardingItemResponse> items = logs.stream()
                .map(BoardingService::toBoardingItem)
                .toList();

        return new BoardingFeedResponse(
                trip.getId(),
                trip.getDirection(),
                trip.getStatus(),
                isBoardingOpen(trip),
                activeCount,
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
        ensureBoardingOpen(trip);

        User student = userRepository
                .findByLoginIdAndRoleWithStop(regNo.trim(), UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "No student found with registration number: " + regNo.trim()));

        Stop studentStop = student.getAssignedStop();
        RouteStop matchedRouteStop = (studentStop != null)
                ? routeStopRepository.findByRouteIdAndStopId(trip.getRoute().getId(), studentStop.getId()).orElse(null)
                : null;
        long boardedCount = boardingLogRepository.countByTripIdAndVoidedFalse(tripId);

        boolean eligible = true;
        String reason = "Eligible for " + trip.getDirection() + " boarding. Check physical ID card before confirming.";

        if (!student.isActive()) {
            eligible = false;
            reason = "Student account is inactive.";
        } else if (studentStop == null) {
            eligible = false;
            reason = "Student is not assigned to any boarding stop.";
        } else if (matchedRouteStop == null) {
            eligible = false;
            reason = "Stop mismatch: route " + trip.getRoute().getRouteCode()
                    + " does not serve student's stop (" + studentStop.getStopName() + ").";
        } else if (boardingLogRepository.existsByTripIdAndStudentIdAndVoidedFalse(tripId, student.getId())) {
            eligible = false;
            reason = "Student has already boarded this trip.";
        } else if (boardingLogRepository.existsByStudentIdAndTripDateAndDirectionAndVoidedFalse(
                student.getId(), trip.getTripDate(), trip.getDirection())) {
            eligible = false;
            reason = "Student has already used their " + trip.getDirection()
                    + " boarding pass for " + trip.getTripDate() + ".";
        } else if (boardedCount >= trip.getBus().getCapacity()) {
            eligible = false;
            reason = "Bus capacity (" + trip.getBus().getCapacity() + ") is already full.";
        }

        return new StudentLookupResponse(
                student.getId(),
                student.getLoginId(),
                student.getFullName(),
                studentStop != null ? studentStop.getId() : null,
                studentStop != null ? studentStop.getStopName() : null,
                matchedRouteStop != null ? matchedRouteStop.getStopOrder() : null,
                trip.getDirection(),
                eligible,
                reason
        );
    }

    @Transactional
    public BoardingConfirmationResponse manualBoard(Long driverId, Long tripId, ManualBoardRequest req) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureBoardingOpen(trip);

        User student = userRepository.findByIdWithStop(req.studentId())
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

        ensureBoardingOpen(trip);
        qrTokenService.validateToken(parsed, trip.getQrSecret());

        User student = userRepository.findByIdWithStop(studentUserId)
                .filter(u -> u.getRole() == UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "Student account not found."));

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

    static boolean isBoardingOpen(Trip trip) {
        if (trip.getDirection() == TripDirection.INBOUND) {
            return trip.getStatus() == TripStatus.BOARDING || trip.getStatus() == TripStatus.IN_TRANSIT;
        }
        return trip.getStatus() == TripStatus.BOARDING;
    }

    private static void ensureBoardingOpen(Trip trip) {
        if (!isBoardingOpen(trip)) {
            String msg = trip.getDirection() == TripDirection.OUTBOUND
                    ? "Outbound boarding is only open at campus while status is BOARDING (current: "
                            + trip.getStatus() + ")."
                    : "Inbound boarding is only open while status is BOARDING or IN_TRANSIT (current: "
                            + trip.getStatus() + ").";
            throw new ApiException(HttpStatus.BAD_REQUEST, "TRIP_NOT_BOARDING", msg);
        }
    }

    private void validateStudentEligibilityOrThrow(Trip trip, User student) {
        if (!student.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "STUDENT_INACTIVE", "Student account is inactive.");
        }
        Stop studentStop = student.getAssignedStop();
        if (studentStop == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NO_ASSIGNED_STOP",
                    "You are not assigned to any boarding stop. Contact transport admin.");
        }
        if (!routeStopRepository.existsByRouteIdAndStopId(trip.getRoute().getId(), studentStop.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "STOP_NOT_SERVED",
                    "Route " + trip.getRoute().getRouteCode()
                            + " does not serve your assigned stop (" + studentStop.getStopName() + ").");
        }
        if (boardingLogRepository.existsByTripIdAndStudentIdAndVoidedFalse(trip.getId(), student.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_BOARDED",
                    "Student has already boarded this trip.");
        }
        if (boardingLogRepository.existsByStudentIdAndTripDateAndDirectionAndVoidedFalse(
                student.getId(), trip.getTripDate(), trip.getDirection())) {
            throw new ApiException(HttpStatus.CONFLICT, "DAILY_LIMIT_REACHED",
                    "You have already used your " + trip.getDirection()
                            + " boarding pass for " + trip.getTripDate() + ".");
        }
        long boardedCount = boardingLogRepository.countByTripIdAndVoidedFalse(trip.getId());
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
        log.setTripDate(trip.getTripDate());
        log.setDirection(trip.getDirection());
        log.setMethod(method);
        log.setOverrideReason(overrideReason);
        log.setVoided(false);

        BoardingLog saved;
        try {
            saved = boardingLogRepository.saveAndFlush(log);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "DAILY_LIMIT_REACHED",
                    "Student has already used their " + trip.getDirection()
                            + " boarding pass for " + trip.getTripDate() + ".");
        }

        long updatedCount = boardingLogRepository.countByTripIdAndVoidedFalse(trip.getId());
        String msg = method == BoardingMethod.QR_SCAN
                ? "Boarding confirmed via QR scan (" + trip.getDirection() + ")."
                : "Manual boarding recorded for " + student.getFullName() + " (" + trip.getDirection() + ").";

        return new BoardingConfirmationResponse(
                saved.getId(),
                trip.getId(),
                trip.getRoute().getRouteCode(),
                trip.getDirection(),
                trip.isReplacement(),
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

    private Map<Long, Long> loadActiveBoardedCounts(List<Trip> trips) {
        if (trips.isEmpty()) {
            return Map.of();
        }
        List<Long> tripIds = trips.stream().map(Trip::getId).toList();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : boardingLogRepository.countActiveByTripIds(tripIds)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static DriverTripResponse toDriverTripResponse(Trip t, long boardedCount) {
        return new DriverTripResponse(
                t.getId(),
                t.getRoute().getId(),
                t.getRoute().getRouteCode(),
                t.getRoute().getRouteName(),
                t.getDirection(),
                t.isReplacement(),
                t.getReplacedTrip() != null ? t.getReplacedTrip().getId() : null,
                isBoardingOpen(t),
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
                b.getBoardedAt(),
                b.isVoided(),
                b.getVoidReason()
        );
    }
}