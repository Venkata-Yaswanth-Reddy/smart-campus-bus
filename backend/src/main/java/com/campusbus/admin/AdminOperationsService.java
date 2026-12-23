package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.*;
import com.campusbus.common.entity.Announcement;
import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.entity.Bus;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Trip;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.AnnouncementPriority;
import com.campusbus.common.enums.BoardingMethod;
import com.campusbus.common.enums.BusStatus;
import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.enums.UserRole;
import com.campusbus.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AdminOperationsService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AdminBusRepository busRepository;
    private final AdminRouteRepository routeRepository;
    private final AdminRouteStopRepository stopRepository;
    private final AdminTripRepository tripRepository;
    private final AdminUserRepository userRepository;
    private final AdminAnnouncementRepository announcementRepository;
    private final AdminBoardingLogRepository boardingLogRepository;

    public AdminOperationsService(
            AdminBusRepository busRepository,
            AdminRouteRepository routeRepository,
            AdminRouteStopRepository stopRepository,
            AdminTripRepository tripRepository,
            AdminUserRepository userRepository,
            AdminAnnouncementRepository announcementRepository,
            AdminBoardingLogRepository boardingLogRepository
    ) {
        this.busRepository = busRepository;
        this.routeRepository = routeRepository;
        this.stopRepository = stopRepository;
        this.tripRepository = tripRepository;
        this.userRepository = userRepository;
        this.announcementRepository = announcementRepository;
        this.boardingLogRepository = boardingLogRepository;
    }

    // --- Buses ---
    @Transactional(readOnly = true)
    public List<BusResponse> listBuses() {
        return busRepository.findAllByOrderByBusNumberAsc().stream()
                .map(AdminOperationsService::toBusResponse)
                .toList();
    }

    @Transactional
    public BusResponse createBus(CreateBusRequest req) {
        String number = req.busNumber().trim().toUpperCase();
        if (busRepository.existsByBusNumberIgnoreCase(number)) {
            throw new ApiException(HttpStatus.CONFLICT, "BUS_EXISTS", "Bus number already exists: " + number);
        }
        Bus bus = new Bus();
        bus.setBusNumber(number);
        bus.setCapacity(req.capacity());
        bus.setStatus(req.status() != null ? req.status() : BusStatus.ACTIVE);
        return toBusResponse(busRepository.save(bus));
    }

    @Transactional
    public BusResponse updateBus(Long id, UpdateBusRequest req) {
        Bus bus = busRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BUS_NOT_FOUND", "Bus not found."));

        if (req.busNumber() != null && !req.busNumber().isBlank()) {
            String number = req.busNumber().trim().toUpperCase();
            if (!number.equalsIgnoreCase(bus.getBusNumber()) && busRepository.existsByBusNumberIgnoreCase(number)) {
                throw new ApiException(HttpStatus.CONFLICT, "BUS_EXISTS", "Bus number already exists: " + number);
            }
            bus.setBusNumber(number);
        }
        if (req.capacity() != null) {
            bus.setCapacity(req.capacity());
        }
        if (req.status() != null) {
            bus.setStatus(req.status());
        }
        return toBusResponse(busRepository.save(bus));
    }

    // --- Routes & Stops ---
    @Transactional(readOnly = true)
    public List<RouteResponse> listRoutes() {
        List<Route> routes = routeRepository.findAllByOrderByRouteCodeAsc();
        Map<Long, List<StopResponse>> stopsByRoute = stopRepository.findAllWithRouteOrdered().stream()
                .collect(Collectors.groupingBy(
                        s -> s.getRoute().getId(),
                        Collectors.mapping(AdminOperationsService::toStopResponse, Collectors.toList())
                ));
        return routes.stream()
                .map(r -> new RouteResponse(
                        r.getId(),
                        r.getRouteCode(),
                        r.getRouteName(),
                        r.isActive(),
                        stopsByRoute.getOrDefault(r.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public RouteResponse createRoute(CreateRouteRequest req) {
        String code = req.routeCode().trim().toUpperCase();
        if (routeRepository.existsByRouteCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "ROUTE_EXISTS", "Route code already exists: " + code);
        }

        Route route = new Route();
        route.setRouteCode(code);
        route.setRouteName(req.routeName().trim());
        route.setActive(req.active() == null || req.active());
        Route savedRoute = routeRepository.save(route);

        List<StopResponse> savedStops = List.of();
        if (req.stops() != null && !req.stops().isEmpty()) {
            Set<Integer> seenOrders = new HashSet<>();
            for (StopInputRequest s : req.stops()) {
                if (!seenOrders.add(s.stopOrder())) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_STOP_ORDER",
                            "Duplicate stopOrder in route: " + s.stopOrder());
                }
            }
            savedStops = req.stops().stream()
                    .map(s -> {
                        RouteStop entity = new RouteStop();
                        entity.setRoute(savedRoute);
                        entity.setStopName(s.stopName().trim());
                        entity.setStopOrder(s.stopOrder());
                        entity.setLatitude(s.latitude());
                        entity.setLongitude(s.longitude());
                        entity.setGeofenceRadiusM(s.geofenceRadiusM() != null ? s.geofenceRadiusM() : 150);
                        entity.setScheduledOffsetMin(s.scheduledOffsetMin());
                        return toStopResponse(stopRepository.save(entity));
                    })
                    .sorted((a, b) -> Integer.compare(a.stopOrder(), b.stopOrder()))
                    .toList();
        }

        return new RouteResponse(savedRoute.getId(), savedRoute.getRouteCode(), savedRoute.getRouteName(),
                savedRoute.isActive(), savedStops);
    }

    @Transactional
    public RouteResponse updateRoute(Long routeId, UpdateRouteRequest req) {
        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        if (req.routeName() != null && !req.routeName().isBlank()) {
            route.setRouteName(req.routeName().trim());
        }
        if (req.active() != null) {
            route.setActive(req.active());
        }
        Route saved = routeRepository.save(route);
        List<StopResponse> stops = stopRepository.findByRouteIdOrderByStopOrderAsc(saved.getId()).stream()
                .map(AdminOperationsService::toStopResponse)
                .toList();
        return new RouteResponse(saved.getId(), saved.getRouteCode(), saved.getRouteName(), saved.isActive(), stops);
    }

    @Transactional
    public StopResponse addStopToRoute(Long routeId, StopInputRequest req) {
        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        if (stopRepository.existsByRouteIdAndStopOrder(routeId, req.stopOrder())) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_ORDER_EXISTS",
                    "Stop order " + req.stopOrder() + " already exists on this route.");
        }
        RouteStop stop = new RouteStop();
        stop.setRoute(route);
        stop.setStopName(req.stopName().trim());
        stop.setStopOrder(req.stopOrder());
        stop.setLatitude(req.latitude());
        stop.setLongitude(req.longitude());
        stop.setGeofenceRadiusM(req.geofenceRadiusM() != null ? req.geofenceRadiusM() : 150);
        stop.setScheduledOffsetMin(req.scheduledOffsetMin());
        return toStopResponse(stopRepository.save(stop));
    }

    @Transactional
    public MessageResponse deleteStopFromRoute(Long routeId, Long stopId) {
        RouteStop stop = stopRepository.findByIdAndRouteId(stopId, routeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOP_NOT_FOUND", "Stop not found on route."));
        if (userRepository.existsByAssignedStopId(stopId)) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_IN_USE",
                    "Cannot delete stop while students are assigned to it.");
        }
        stopRepository.delete(stop);
        return new MessageResponse("Stop deleted.");
    }

    // --- Trips & Boarding Audit ---
    @Transactional(readOnly = true)
    public List<TripResponse> listTrips(LocalDate date) {
        List<Trip> trips = (date != null)
                ? tripRepository.findByTripDateWithDetails(date)
                : tripRepository.findAllWithDetails();
        return trips.stream().map(AdminOperationsService::toTripResponse).toList();
    }

    @Transactional
    public TripResponse createTrip(CreateTripRequest req) {
        Route route = routeRepository.findById(req.routeId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        if (!route.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROUTE_INACTIVE", "Cannot schedule trip on an inactive route.");
        }

        Bus bus = busRepository.findById(req.busId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BUS_NOT_FOUND", "Bus not found."));
        if (bus.getStatus() != BusStatus.ACTIVE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BUS_IN_MAINTENANCE", "Selected bus is under maintenance.");
        }

        User driver = userRepository.findById(req.driverId())
                .filter(u -> u.getRole() == UserRole.DRIVER)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DRIVER_NOT_FOUND", "Driver not found."));
        if (!driver.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DRIVER_INACTIVE", "Selected driver account is inactive.");
        }

        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setBus(bus);
        trip.setDriver(driver);
        trip.setTripDate(req.tripDate());
        trip.setScheduledStartTime(req.scheduledStartTime());
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSignalStatus(SignalStatus.OK);
        trip.setIncidentFlag(IncidentFlag.NONE);
        trip.setQrSecret(generateQrSecret());
        trip.setLastReachedStopOrder(0);
        trip.setCurrentDelayMin(0);

        Trip saved = tripRepository.save(trip);
        return toTripResponse(saved);
    }

    @Transactional(readOnly = true)
    public TripBoardingsResponse listTripBoardings(Long tripId, BoardingMethod method) {
        Trip trip = tripRepository.findByIdWithDetails(tripId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRIP_NOT_FOUND", "Trip not found."));

        List<BoardingLog> logs = (method != null)
                ? boardingLogRepository.findByTripIdAndMethodWithStudent(tripId, method)
                : boardingLogRepository.findByTripIdWithStudent(tripId);

        long manualOverrides = logs.stream()
                .filter(b -> b.getMethod() == BoardingMethod.MANUAL_ID_CHECK)
                .count();

        List<BoardingAuditItemResponse> items = logs.stream()
                .map(b -> new BoardingAuditItemResponse(
                        b.getId(),
                        b.getStudent().getId(),
                        b.getStudent().getLoginId(),
                        b.getStudent().getFullName(),
                        b.getMethod(),
                        b.getOverrideReason(),
                        b.getBoardedAt()
                ))
                .toList();

        return new TripBoardingsResponse(
                trip.getId(),
                trip.getRoute().getRouteCode(),
                trip.getBus().getBusNumber(),
                trip.getBus().getCapacity(),
                items.size(),
                manualOverrides,
                items
        );
    }

    // --- Announcements ---
    @Transactional(readOnly = true)
    public List<AnnouncementResponse> listAnnouncements() {
        return announcementRepository.findAllWithDetails().stream()
                .map(AdminOperationsService::toAnnouncementResponse)
                .toList();
    }

    @Transactional
    public AnnouncementResponse createAnnouncement(Long adminUserId, CreateAnnouncementRequest req) {
        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ADMIN_NOT_FOUND", "Admin user not found."));

        Route route = null;
        if (req.routeId() != null) {
            route = routeRepository.findById(req.routeId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        }

        Announcement notice = new Announcement();
        notice.setTitle(req.title().trim());
        notice.setBody(req.body().trim());
        notice.setRoute(route);
        notice.setPriority(req.priority() != null ? req.priority() : AnnouncementPriority.NORMAL);
        notice.setCreatedBy(admin);
        notice.setExpiresAt(req.expiresAt());

        return toAnnouncementResponse(announcementRepository.save(notice));
    }

    @Transactional
    public MessageResponse deleteAnnouncement(Long id) {
        if (!announcementRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ANNOUNCEMENT_NOT_FOUND", "Announcement not found.");
        }
        announcementRepository.deleteById(id);
        return new MessageResponse("Announcement deleted.");
    }

    private static String generateQrSecret() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    static BusResponse toBusResponse(Bus b) {
        return new BusResponse(b.getId(), b.getBusNumber(), b.getCapacity(), b.getStatus());
    }

    static StopResponse toStopResponse(RouteStop s) {
        return new StopResponse(
                s.getId(),
                s.getStopName(),
                s.getStopOrder(),
                s.getLatitude(),
                s.getLongitude(),
                s.getGeofenceRadiusM(),
                s.getScheduledOffsetMin()
        );
    }

    static TripResponse toTripResponse(Trip t) {
        return new TripResponse(
                t.getId(),
                t.getRoute().getId(),
                t.getRoute().getRouteCode(),
                t.getRoute().getRouteName(),
                t.getBus().getId(),
                t.getBus().getBusNumber(),
                t.getBus().getCapacity(),
                t.getDriver().getId(),
                t.getDriver().getLoginId(),
                t.getDriver().getFullName(),
                t.getTripDate(),
                t.getScheduledStartTime(),
                t.getStatus(),
                t.getSignalStatus(),
                t.getIncidentFlag(),
                t.getIncidentNote(),
                t.getLastReachedStopOrder(),
                t.getCurrentDelayMin()
        );
    }

    static AnnouncementResponse toAnnouncementResponse(Announcement a) {
        Route r = a.getRoute();
        return new AnnouncementResponse(
                a.getId(),
                a.getTitle(),
                a.getBody(),
                r != null ? r.getId() : null,
                r != null ? r.getRouteCode() : null,
                r != null ? r.getRouteName() : null,
                a.getPriority(),
                a.getCreatedBy().getFullName(),
                a.getCreatedAt(),
                a.getExpiresAt()
        );
    }
}