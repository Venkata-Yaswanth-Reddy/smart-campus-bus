package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.*;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class StudentHomeService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final AdminUserRepository userRepository;
    private final AdminRouteStopRepository stopRepository;
    private final AdminTripRepository tripRepository;
    private final AdminAnnouncementRepository announcementRepository;

    public StudentHomeService(
            AdminUserRepository userRepository,
            AdminRouteStopRepository stopRepository,
            AdminTripRepository tripRepository,
            AdminAnnouncementRepository announcementRepository
    ) {
        this.userRepository = userRepository;
        this.stopRepository = stopRepository;
        this.tripRepository = tripRepository;
        this.announcementRepository = announcementRepository;
    }

    @Transactional(readOnly = true)
    public StudentHomeResponse getStudentHome(Long studentUserId) {
        User student = userRepository.findByIdWithRouteAndStop(studentUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Student account not found."));

        Instant now = Instant.now();
        LocalDate today = LocalDate.now(IST);

        Route assignedRoute = student.getAssignedRoute();
        RouteResponse routeDto = null;
        List<TripResponse> todayTrips = List.of();
        List<AnnouncementResponse> notices;

        if (assignedRoute != null) {
            List<StopResponse> stops = stopRepository.findByRouteIdOrderByStopOrderAsc(assignedRoute.getId())
                    .stream()
                    .map(AdminOperationsService::toStopResponse)
                    .toList();
            routeDto = new RouteResponse(
                    assignedRoute.getId(),
                    assignedRoute.getRouteCode(),
                    assignedRoute.getRouteName(),
                    assignedRoute.isActive(),
                    stops
            );

            todayTrips = tripRepository.findByRouteIdAndTripDateWithDetails(assignedRoute.getId(), today)
                    .stream()
                    .map(AdminOperationsService::toTripResponse)
                    .toList();

            notices = announcementRepository.findActiveForRoute(assignedRoute.getId(), now)
                    .stream()
                    .map(AdminOperationsService::toAnnouncementResponse)
                    .toList();
        } else {
            notices = announcementRepository.findActiveGlobal(now)
                    .stream()
                    .map(AdminOperationsService::toAnnouncementResponse)
                    .toList();
        }

        TripResponse activeTrip = pickPrimaryTrip(todayTrips);
        StopResponse assignedStop = student.getAssignedStop() != null
                ? AdminOperationsService.toStopResponse(student.getAssignedStop())
                : null;

        return new StudentHomeResponse(
                AdminUserService.toUserSummary(student),
                routeDto,
                assignedStop,
                activeTrip,
                todayTrips,
                notices
        );
    }

    private static TripResponse pickPrimaryTrip(List<TripResponse> trips) {
        if (trips.isEmpty()) {
            return null;
        }
        return trips.stream()
                .filter(t -> t.status() == TripStatus.IN_TRANSIT || t.status() == TripStatus.BOARDING)
                .findFirst()
                .orElseGet(() -> trips.stream()
                        .filter(t -> t.status() == TripStatus.SCHEDULED)
                        .findFirst()
                        .orElse(trips.get(trips.size() - 1)));
    }
}