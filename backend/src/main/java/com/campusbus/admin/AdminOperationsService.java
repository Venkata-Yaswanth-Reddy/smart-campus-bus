package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.*;
import com.campusbus.common.entity.Announcement;
import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.entity.Bus;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Stop;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AdminOperationsService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AdminStopRepository masterStopRepository;
    private final AdminBusRepository busRepository;
    private final AdminRouteRepository routeRepository;
    private final AdminRouteStopRepository routeStopRepository;
    private final AdminTripRepository tripRepository;
    private final AdminUserRepository userRepository;
    private final AdminAnnouncementRepository announcementRepository;
    private final AdminBoardingLogRepository boardingLogRepository;

    public AdminOperationsService(
            AdminStopRepository masterStopRepository,
            AdminBusRepository busRepository,
            AdminRouteRepository routeRepository,
            AdminRouteStopRepository routeStopRepository,
            AdminTripRepository tripRepository,
            AdminUserRepository userRepository,
            AdminAnnouncementRepository announcementRepository,
            AdminBoardingLogRepository boardingLogRepository
    ) {
        this.masterStopRepository = masterStopRepository;
        this.busRepository = busRepository;
        this.routeRepository = routeRepository;
        this.routeStopRepository = routeStopRepository;
        this.tripRepository = tripRepository;
        this.userRepository = userRepository;
        this.announcementRepository = announcementRepository;
        this.boardingLogRepository = boardingLogRepository;
    }

    // --- Master Stops ---
    @Transactional(readOnly = true)
    public List<MasterStopResponse> listMasterStops(Boolean active) {
        List<Stop> stops = Boolean.TRUE.equals(active)
                ? masterStopRepository.findByActiveTrueOrderByStopNameAsc()
                : masterStopRepository.findAllByOrderByStopNameAsc();
        return stops.stream()
                .filter(s -> active == null || s.isActive() == active)
                .map(AdminOperationsService::toMasterStopResponse)
                .toList();
    }

    @Transactional
    public MasterStopResponse createMasterStop(CreateMasterStopRequest req) {
        String name = req.stopName().trim();
        if (masterStopRepository.existsByStopNameIgnoreCase(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_EXISTS", "Master stop already exists: " + name);
        }
        Stop stop = new Stop();
        stop.setStopName(name);
        stop.setLatitude(req.latitude());
        stop.setLongitude(req.longitude());
        stop.setDefaultGeofenceRadiusM(req.defaultGeofenceRadiusM() != null ? req.defaultGeofenceRadiusM() : 150);
        stop.setActive(true);
        return toMasterStopResponse(masterStopRepository.save(stop));
    }

    @Transactional
    public MasterStopResponse updateMasterStop(Long id, UpdateMasterStopRequest req) {
        Stop stop = masterStopRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOP_NOT_FOUND", "Master stop not found."));

        if (req.stopName() != null && !req.stopName().isBlank()) {
            String name = req.stopName().trim();
            if (!name.equalsIgnoreCase(stop.getStopName()) && masterStopRepository.existsByStopNameIgnoreCase(name)) {
                throw new ApiException(HttpStatus.CONFLICT, "STOP_EXISTS", "Master stop already exists: " + name);
            }
            stop.setStopName(name);
        }
        if (req.latitude() != null) {
            stop.setLatitude(req.latitude());
        }
        if (req.longitude() != null) {
            stop.setLongitude(req.longitude());
        }
        if (req.defaultGeofenceRadiusM() != null) {
            stop.setDefaultGeofenceRadiusM(req.defaultGeofenceRadiusM());
        }
        if (req.active() != null) {
            stop.setActive(req.active());
        }
        return toMasterStopResponse(masterStopRepository.save(stop));
    }
    @Transactional
    public MessageResponse deleteMasterStop(Long id) {
        Stop stop = masterStopRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOP_NOT_FOUND", "Master stop not found."));
        if (routeStopRepository.existsByStopId(id) || userRepository.existsByAssignedStopId(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_IN_USE",
                    "Cannot delete stop while it is attached to a route or assigned to students. Deactivate it instead.");
        }
        try {
            masterStopRepository.delete(stop);
            masterStopRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_IN_USE",
                    "Cannot delete stop because it is referenced by existing records. Deactivate it instead.");
        }
        return new MessageResponse("Master stop deleted.");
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
    @Transactional
    public MessageResponse deleteBus(Long id) {
        Bus bus = busRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BUS_NOT_FOUND", "Bus not found."));
        try {
            busRepository.delete(bus);
            busRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "BUS_IN_USE",
                    "Cannot delete bus because trips reference it. Set it to MAINTENANCE instead.");
        }
        return new MessageResponse("Bus deleted.");
    }

    // --- Directional Routes & Route Stops ---
    @Transactional(readOnly = true)
    public List<RouteResponse> listRoutes() {
        List<Route> routes = routeRepository.findAllByOrderByRouteCodeAsc();
        Map<Long, List<StopResponse>> stopsByRoute = routeStopRepository.findAllWithRouteAndStopOrdered().stream()
                .collect(Collectors.groupingBy(
                        s -> s.getRoute().getId(),
                        Collectors.mapping(AdminOperationsService::toStopResponse, Collectors.toList())
                ));
        return routes.stream()
                .map(r -> new RouteResponse(
                        r.getId(),
                        r.getRouteCode(),
                        r.getRouteName(),
                        r.getDirection(),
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
        route.setDirection(req.direction());
        route.setActive(req.active() == null || req.active());
        Route savedRoute = routeRepository.save(route);

        List<StopResponse> savedStops = List.of();
        if (req.stops() != null && !req.stops().isEmpty()) {
            Set<Integer> seenOrders = new HashSet<>();
            Set<Long> seenStopIds = new HashSet<>();
            for (RouteStopInputRequest s : req.stops()) {
                if (!seenOrders.add(s.stopOrder())) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_STOP_ORDER",
                            "Duplicate stopOrder in route: " + s.stopOrder());
                }
                if (!seenStopIds.add(s.stopId())) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_STOP_IN_ROUTE",
                            "Stop #" + s.stopId() + " cannot appear twice on the same route.");
                }
            }
            savedStops = req.stops().stream()
                    .map(s -> {
                        Stop masterStop = loadActiveMasterStop(s.stopId());
                        RouteStop entity = new RouteStop();
                        entity.setRoute(savedRoute);
                        entity.setStop(masterStop);
                        entity.setStopOrder(s.stopOrder());
                        entity.setGeofenceRadiusM(
                                s.geofenceRadiusM() != null
                                        ? s.geofenceRadiusM()
                                        : masterStop.getDefaultGeofenceRadiusM()
                        );
                        entity.setScheduledOffsetMin(s.scheduledOffsetMin());
                        return toStopResponse(routeStopRepository.save(entity));
                    })
                    .sorted(Comparator.comparingInt(StopResponse::stopOrder))
                    .toList();
        }

        return new RouteResponse(
                savedRoute.getId(),
                savedRoute.getRouteCode(),
                savedRoute.getRouteName(),
                savedRoute.getDirection(),
                savedRoute.isActive(),
                savedStops
        );
    }

    @Transactional
    public RouteResponse updateRoute(Long routeId, UpdateRouteRequest req) {
        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        if (req.routeName() != null && !req.routeName().isBlank()) {
            route.setRouteName(req.routeName().trim());
        }
        if (req.direction() != null) {
            route.setDirection(req.direction());
        }
        if (req.active() != null) {
            route.setActive(req.active());
        }
        Route saved = routeRepository.save(route);
        List<StopResponse> stops = routeStopRepository.findByRouteIdWithStopOrderByStopOrderAsc(saved.getId())
                .stream()
                .map(AdminOperationsService::toStopResponse)
                .toList();
        return new RouteResponse(
                saved.getId(),
                saved.getRouteCode(),
                saved.getRouteName(),
                saved.getDirection(),
                saved.isActive(),
                stops
        );
    }

    @Transactional
    public StopResponse addStopToRoute(Long routeId, RouteStopInputRequest req) {
        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        Stop masterStop = loadActiveMasterStop(req.stopId());

        if (routeStopRepository.existsByRouteIdAndStopOrder(routeId, req.stopOrder())) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_ORDER_EXISTS",
                    "Stop order " + req.stopOrder() + " already exists on this route.");
        }
        if (routeStopRepository.existsByRouteIdAndStopId(routeId, masterStop.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_ALREADY_ON_ROUTE",
                    "Stop '" + masterStop.getStopName() + "' is already on this route.");
        }

        RouteStop rs = new RouteStop();
        rs.setRoute(route);
        rs.setStop(masterStop);
        rs.setStopOrder(req.stopOrder());
        rs.setGeofenceRadiusM(
                req.geofenceRadiusM() != null
                        ? req.geofenceRadiusM()
                        : masterStop.getDefaultGeofenceRadiusM()
        );
        rs.setScheduledOffsetMin(req.scheduledOffsetMin());
        return toStopResponse(routeStopRepository.save(rs));
    }

    @Transactional
    public MessageResponse deleteStopFromRoute(Long routeId, Long routeStopId) {
        RouteStop rs = routeStopRepository.findByIdAndRouteIdWithStop(routeStopId, routeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOP_NOT_FOUND",
                        "Stop assignment not found on route."));
        try {
            routeStopRepository.delete(rs);
            routeStopRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "ROUTE_STOP_IN_USE",
                    "Cannot remove stop from route because trip arrival logs reference it.");
        }
        return new MessageResponse("Stop removed from route.");
    }
    @Transactional
    public MessageResponse deleteRoute(Long id) {
        Route route = routeRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        try {
            routeRepository.delete(route);
            routeRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "ROUTE_IN_USE",
                    "Cannot delete route because trips or announcements reference it. Deactivate it instead.");
        }
        return new MessageResponse("Route deleted.");
    }

    // --- Trips, Cancel/Replace & Boarding Audit ---
    @Transactional(readOnly = true)
    public List<TripResponse> listTrips(LocalDate date) {
        List<Trip> trips = (date != null)
                ? tripRepository.findByTripDateWithDetails(date)
                : tripRepository.findAllWithDetails();
        Map<Long, Long> counts = loadActiveBoardedCounts(trips);
        return trips.stream()
                .map(t -> toTripResponse(t, counts.getOrDefault(t.getId(), 0L)))
                .toList();
    }

    @Transactional
    public TripResponse createTrip(CreateTripRequest req) {
        Route route = routeRepository.findById(req.routeId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
        if (!route.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROUTE_INACTIVE",
                    "Cannot schedule trip on an inactive route.");
        }

        Bus bus = loadActiveBus(req.busId());
        User driver = loadActiveDriver(req.driverId());

        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setDirection(route.getDirection());
        trip.setReplacement(false);
        trip.setReplacedTrip(null);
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
        return toTripResponse(saved, 0L);
    }

    @Transactional
    public CancelTripResponse cancelTrip(Long tripId, CancelTripRequest req) {
        Trip trip = tripRepository.findByIdWithDetails(tripId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRIP_NOT_FOUND", "Trip not found."));

        if (trip.getStatus() == TripStatus.COMPLETED || trip.getStatus() == TripStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TRIP_CANNOT_BE_CANCELLED",
                    "Trip is already " + trip.getStatus() + " and cannot be cancelled.");
        }

        String voidReason = (req != null && req.reason() != null && !req.reason().isBlank())
                ? req.reason().trim()
                : "Cancelled by transport admin";

        trip.setStatus(TripStatus.CANCELLED);
        Trip saved = tripRepository.save(trip);
        int refunded = boardingLogRepository.voidActiveByTripId(saved.getId(), Instant.now(), voidReason);

        String msg = "Trip #" + saved.getId() + " cancelled. "
                + refunded + " boarding pass(es) refunded.";
        return new CancelTripResponse(toTripResponse(saved, 0L), refunded, msg);
    }

    @Transactional
    public ReplaceTripResponse replaceTrip(Long originalTripId, ReplaceTripRequest req) {
        Trip original = tripRepository.findByIdWithDetails(originalTripId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRIP_NOT_FOUND", "Original trip not found."));

        if (original.getStatus() == TripStatus.COMPLETED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TRIP_ALREADY_COMPLETED",
                    "Cannot dispatch a replacement for a COMPLETED trip.");
        }

        Bus replacementBus = loadActiveBus(req.busId());
        User replacementDriver = loadActiveDriver(req.driverId());

        int refunded = 0;
        if (original.getStatus() != TripStatus.CANCELLED) {
            String voidReason = (req.cancelReason() != null && !req.cancelReason().isBlank())
                    ? req.cancelReason().trim()
                    : "Cancelled and replaced with bus " + replacementBus.getBusNumber();
            original.setStatus(TripStatus.CANCELLED);
            tripRepository.save(original);
            refunded = boardingLogRepository.voidActiveByTripId(original.getId(), Instant.now(), voidReason);
        }

        Trip replacement = new Trip();
        replacement.setRoute(original.getRoute());
        replacement.setDirection(original.getDirection());
        replacement.setReplacement(true);
        replacement.setReplacedTrip(original);
        replacement.setBus(replacementBus);
        replacement.setDriver(replacementDriver);
        replacement.setTripDate(original.getTripDate());
        replacement.setScheduledStartTime(
                req.scheduledStartTime() != null ? req.scheduledStartTime() : original.getScheduledStartTime()
        );
        replacement.setStatus(TripStatus.SCHEDULED);
        replacement.setSignalStatus(SignalStatus.OK);
        replacement.setIncidentFlag(IncidentFlag.NONE);
        replacement.setQrSecret(generateQrSecret());
        replacement.setLastReachedStopOrder(0);
        replacement.setCurrentDelayMin(0);

        Trip savedReplacement = tripRepository.save(replacement);
        String msg = "Replacement Trip #" + savedReplacement.getId() + " (" + replacementBus.getBusNumber()
                + ") dispatched for Trip #" + original.getId() + ". "
                + refunded + " boarding pass(es) refunded.";

        return new ReplaceTripResponse(
                toTripResponse(original, 0L),
                toTripResponse(savedReplacement, 0L),
                refunded,
                msg
        );
    }

    @Transactional(readOnly = true)
    public TripBoardingsResponse listTripBoardings(Long tripId, BoardingMethod method) {
        Trip trip = tripRepository.findByIdWithDetails(tripId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRIP_NOT_FOUND", "Trip not found."));

        List<BoardingLog> logs = (method != null)
                ? boardingLogRepository.findByTripIdAndMethodWithStudent(tripId, method)
                : boardingLogRepository.findByTripIdWithStudent(tripId);

        int activeBoarded = (int) logs.stream().filter(b -> !b.isVoided()).count();
        int voidedCount = logs.size() - activeBoarded;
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
                        b.getBoardedAt(),
                        b.isVoided(),
                        b.getVoidedAt(),
                        b.getVoidReason()
                ))
                .toList();

        return new TripBoardingsResponse(
                trip.getId(),
                trip.getRoute().getRouteCode(),
                trip.getDirection(),
                trip.getBus().getBusNumber(),
                trip.getBus().getCapacity(),
                activeBoarded,
                voidedCount,
                items.size(),
                manualOverrides,
                items
        );
    }
    @Transactional
    public MessageResponse deleteTrip(Long tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRIP_NOT_FOUND", "Trip not found."));
        if (trip.getStatus() != TripStatus.SCHEDULED) {
            throw new ApiException(HttpStatus.CONFLICT, "TRIP_IN_USE",
                    "Only SCHEDULED trips can be deleted. Use Cancel for active trips.");
        }
        if (!boardingLogRepository.findByTripIdWithStudent(tripId).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "TRIP_HAS_BOARDINGS",
                    "Cannot delete trip with existing boarding records.");
        }
        try {
            tripRepository.delete(trip);
            tripRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "TRIP_IN_USE",
                    "Cannot delete trip because other records reference it.");
        }
        return new MessageResponse("Trip #" + tripId + " deleted.");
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
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ADMIN_NOT_FOUND",
                        "Admin user not found."));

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

    private Stop loadActiveMasterStop(Long stopId) {
        Stop stop = masterStopRepository.findById(stopId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOP_NOT_FOUND",
                        "Master stop not found: " + stopId));
        if (!stop.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "STOP_INACTIVE",
                    "Master stop '" + stop.getStopName() + "' is inactive.");
        }
        return stop;
    }

    private Bus loadActiveBus(Long busId) {
        Bus bus = busRepository.findById(busId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BUS_NOT_FOUND", "Bus not found."));
        if (bus.getStatus() != BusStatus.ACTIVE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BUS_IN_MAINTENANCE",
                    "Selected bus is under maintenance.");
        }
        return bus;
    }

    private User loadActiveDriver(Long driverId) {
        User driver = userRepository.findById(driverId)
                .filter(u -> u.getRole() == UserRole.DRIVER)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DRIVER_NOT_FOUND", "Driver not found."));
        if (!driver.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DRIVER_INACTIVE",
                    "Selected driver account is inactive.");
        }
        return driver;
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

    private static String generateQrSecret() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    static MasterStopResponse toMasterStopResponse(Stop s) {
        return new MasterStopResponse(
                s.getId(),
                s.getStopName(),
                s.getLatitude(),
                s.getLongitude(),
                s.getDefaultGeofenceRadiusM(),
                s.isActive()
        );
    }

    static BusResponse toBusResponse(Bus b) {
        return new BusResponse(b.getId(), b.getBusNumber(), b.getCapacity(), b.getStatus());
    }

    static StopResponse toStopResponse(RouteStop rs) {
        Stop s = rs.getStop();
        return new StopResponse(
                rs.getId(),
                s.getId(),
                s.getStopName(),
                rs.getStopOrder(),
                s.getLatitude(),
                s.getLongitude(),
                rs.getGeofenceRadiusM(),
                rs.getScheduledOffsetMin()
        );
    }

    static TripResponse toTripResponse(Trip t, long boardedCount) {
        return new TripResponse(
                t.getId(),
                t.getRoute().getId(),
                t.getRoute().getRouteCode(),
                t.getRoute().getRouteName(),
                t.getDirection(),
                t.isReplacement(),
                t.getReplacedTrip() != null ? t.getReplacedTrip().getId() : null,
                t.getBus().getId(),
                t.getBus().getBusNumber(),
                t.getBus().getCapacity(),
                boardedCount,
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