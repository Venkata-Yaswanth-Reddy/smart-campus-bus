package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.*;
import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Stop;
import com.campusbus.common.entity.Trip;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StudentHomeService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final AdminUserRepository userRepository;
    private final AdminRouteStopRepository routeStopRepository;
    private final AdminTripRepository tripRepository;
    private final AdminBoardingLogRepository boardingLogRepository;
    private final AdminAnnouncementRepository announcementRepository;

    public StudentHomeService(
            AdminUserRepository userRepository,
            AdminRouteStopRepository routeStopRepository,
            AdminTripRepository tripRepository,
            AdminBoardingLogRepository boardingLogRepository,
            AdminAnnouncementRepository announcementRepository
    ) {
        this.userRepository = userRepository;
        this.routeStopRepository = routeStopRepository;
        this.tripRepository = tripRepository;
        this.boardingLogRepository = boardingLogRepository;
        this.announcementRepository = announcementRepository;
    }

    @Transactional(readOnly = true)
    public StudentHomeResponse getStudentHome(Long studentUserId) {
        User student = userRepository.findByIdWithRouteAndStop(studentUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "Student account not found."));

        Instant now = Instant.now();
        LocalDate today = LocalDate.now(IST);

        Stop assignedStop = student.getAssignedStop();
        MasterStopResponse stopDto = assignedStop != null
                ? AdminOperationsService.toMasterStopResponse(assignedStop)
                : null;

        List<RouteResponse> eligibleRoutes = List.of();
        List<StudentHomeTripSummary> todayTrips = List.of();
        List<AnnouncementResponse> notices;

        if (assignedStop != null) {
            List<RouteStop> matches = routeStopRepository.findByStopIdWithActiveRouteAndStop(assignedStop.getId());
            Map<Long, Route> uniqueRoutes = new LinkedHashMap<>();
            for (RouteStop rs : matches) {
                uniqueRoutes.putIfAbsent(rs.getRoute().getId(), rs.getRoute());
            }

            if (!uniqueRoutes.isEmpty()) {
                List<Long> routeIds = List.copyOf(uniqueRoutes.keySet());
                Map<Long, List<StopResponse>> stopsByRoute = routeStopRepository
                        .findByRouteIdInWithStopOrdered(routeIds)
                        .stream()
                        .collect(Collectors.groupingBy(
                                rs -> rs.getRoute().getId(),
                                Collectors.mapping(AdminOperationsService::toStopResponse, Collectors.toList())
                        ));

                eligibleRoutes = uniqueRoutes.values().stream()
                        .map(r -> new RouteResponse(
                                r.getId(),
                                r.getRouteCode(),
                                r.getRouteName(),
                                r.getDirection(),
                                r.isActive(),
                                stopsByRoute.getOrDefault(r.getId(), List.of())
                        ))
                        .toList();

                List<Trip> trips = tripRepository.findByRouteIdInAndTripDateWithDetails(routeIds, today);
                Map<Long, Long> counts = loadActiveBoardedCounts(trips);

                todayTrips = trips.stream()
                        .sorted(Comparator
                                .comparingInt((Trip t) -> statusPriority(t.getStatus()))
                                .thenComparing(Trip::getScheduledStartTime))
                        .map(t -> toStudentTripSummary(t, counts.getOrDefault(t.getId(), 0L)))
                        .toList();

                notices = announcementRepository.findActiveForRoutes(routeIds, now)
                        .stream()
                        .map(AdminOperationsService::toAnnouncementResponse)
                        .toList();
            } else {
                notices = announcementRepository.findActiveGlobal(now)
                        .stream()
                        .map(AdminOperationsService::toAnnouncementResponse)
                        .toList();
            }
        } else {
            notices = announcementRepository.findActiveGlobal(now)
                    .stream()
                    .map(AdminOperationsService::toAnnouncementResponse)
                    .toList();
        }

        DailyPassStatus dailyPass = computeDailyPass(student.getId(), today);

        return new StudentHomeResponse(
                AdminUserService.toUserSummary(student),
                stopDto,
                dailyPass,
                eligibleRoutes,
                todayTrips,
                notices
        );
    }

    private DailyPassStatus computeDailyPass(Long studentId, LocalDate today) {
        List<BoardingLog> logs = boardingLogRepository.findByStudentIdAndTripDate(studentId, today);
        boolean inboundUsed = logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.INBOUND && !b.isVoided());
        boolean inboundRefunded = !inboundUsed && logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.INBOUND && b.isVoided());
        boolean outboundUsed = logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.OUTBOUND && !b.isVoided());
        boolean outboundRefunded = !outboundUsed && logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.OUTBOUND && b.isVoided());
        return new DailyPassStatus(inboundUsed, inboundRefunded, outboundUsed, outboundRefunded);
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

    private static StudentHomeTripSummary toStudentTripSummary(Trip t, long activeBoardedCount) {
        boolean showOccupancy = shouldShowOccupancyToStudent(t.getDirection(), t.getStatus());
        return new StudentHomeTripSummary(
                t.getId(),
                t.getRoute().getId(),
                t.getRoute().getRouteCode(),
                t.getRoute().getRouteName(),
                t.getDirection(),
                t.isReplacement(),
                t.getReplacedTrip() != null ? t.getReplacedTrip().getId() : null,
                t.getBus().getBusNumber(),
                t.getBus().getCapacity(),
                showOccupancy,
                showOccupancy ? activeBoardedCount : null,
                t.getDriver().getFullName(),
                t.getTripDate(),
                t.getScheduledStartTime(),
                t.getStatus(),
                t.getSignalStatus(),
                t.getIncidentFlag(),
                t.getIncidentNote(),
                t.getCurrentDelayMin()
        );
    }

    private static boolean shouldShowOccupancyToStudent(TripDirection direction, TripStatus status) {
        if (direction == TripDirection.INBOUND) {
            return status == TripStatus.BOARDING || status == TripStatus.IN_TRANSIT;
        }
        return status == TripStatus.BOARDING;
    }

    private static int statusPriority(TripStatus status) {
        return switch (status) {
            case IN_TRANSIT -> 0;
            case BOARDING -> 1;
            case SCHEDULED -> 2;
            case COMPLETED -> 3;
            case CANCELLED -> 4;
        };
    }
}