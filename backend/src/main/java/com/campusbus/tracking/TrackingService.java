package com.campusbus.tracking;

import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Stop;
import com.campusbus.common.entity.Trip;
import com.campusbus.common.entity.TripStopLog;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.StopLogSource;
import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.common.exception.ApiException;
import com.campusbus.tracking.TrackingDtos.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TrackingService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final TrackingTripRepository tripRepository;
    private final TrackingRouteRepository routeRepository;
    private final TrackingRouteStopRepository routeStopRepository;
    private final TrackingTripStopLogRepository stopLogRepository;
    private final TrackingBoardingLogRepository boardingLogRepository;
    private final TrackingUserRepository userRepository;

    public TrackingService(
            TrackingTripRepository tripRepository,
            TrackingRouteRepository routeRepository,
            TrackingRouteStopRepository routeStopRepository,
            TrackingTripStopLogRepository stopLogRepository,
            TrackingBoardingLogRepository boardingLogRepository,
            TrackingUserRepository userRepository
    ) {
        this.tripRepository = tripRepository;
        this.routeRepository = routeRepository;
        this.routeStopRepository = routeStopRepository;
        this.stopLogRepository = stopLogRepository;
        this.boardingLogRepository = boardingLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public TripTrackingResponse getDriverTripTracking(Long driverId, Long tripId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        List<RouteStop> routeStops = routeStopRepository.findByRouteIdWithStopOrderByStopOrderAsc(trip.getRoute().getId());
        Map<Long, TripStopLog> logsByRouteStopId = loadLogsByRouteStopId(trip.getId());
        long boardedCount = boardingLogRepository.countByTripIdAndVoidedFalse(trip.getId());
        return buildTripTrackingResponse(
                trip, routeStops, logsByRouteStopId, boardedCount, true, null, Instant.now()
        );
    }

    @Transactional
    public GpsPingResponse recordGpsPing(Long driverId, Long tripId, GpsPingRequest req) {
        if (!Double.isFinite(req.lat()) || !Double.isFinite(req.lng())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATES",
                    "Latitude and longitude must be finite numbers.");
        }

        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureInTransit(trip);

        Instant now = Instant.now();
        trip.setLastLat(req.lat());
        trip.setLastLng(req.lng());
        trip.setLastPingAt(now);
        trip.setSignalStatus(SignalStatus.OK);

        List<RouteStop> stops = routeStopRepository.findByRouteIdWithStopOrderByStopOrderAsc(trip.getRoute().getId());
        Map<Long, TripStopLog> logsByRouteStopId = loadLogsByRouteStopId(trip.getId());
        List<String> autoReachedStopNames = new ArrayList<>();

        for (RouteStop rs : stops) {
            if (logsByRouteStopId.containsKey(rs.getId())) {
                continue;
            }
            Stop masterStop = rs.getStop();
            double distMeters = GeoUtils.haversineMeters(
                    req.lat(), req.lng(), masterStop.getLatitude(), masterStop.getLongitude()
            );
            if (distMeters <= rs.getGeofenceRadiusM()) {
                TripStopLog log = new TripStopLog();
                log.setTrip(trip);
                log.setStop(rs);
                log.setStopOrder(rs.getStopOrder());
                log.setReachedAt(now);
                log.setSource(StopLogSource.AUTO_GPS);
                stopLogRepository.save(log);
                logsByRouteStopId.put(rs.getId(), log);

                applyStopReachedToTrip(trip, rs, now);
                autoReachedStopNames.add(masterStop.getStopName());
            }
        }

        Trip saved = tripRepository.save(trip);
        return new GpsPingResponse(
                saved.getId(),
                saved.getLastLat(),
                saved.getLastLng(),
                saved.getLastPingAt(),
                saved.getSignalStatus(),
                saved.getLastReachedStopOrder(),
                logsByRouteStopId.size(),
                saved.getCurrentDelayMin(),
                autoReachedStopNames
        );
    }

    @Transactional
    public StopReachResponse markStopReachedManual(Long driverId, Long tripId, Long routeStopId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureInTransit(trip);

        RouteStop rs = routeStopRepository.findByIdAndRouteIdWithStop(routeStopId, trip.getRoute().getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STOP_FOR_ROUTE",
                        "Stop does not belong to this trip's route."));

        String stopName = rs.getStop().getStopName();
        if (stopLogRepository.existsByTripIdAndStopId(tripId, routeStopId)) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_ALREADY_REACHED",
                    "Stop #" + rs.getStopOrder() + " (" + stopName + ") is already marked reached.");
        }

        Instant now = Instant.now();
        TripStopLog log = new TripStopLog();
        log.setTrip(trip);
        log.setStop(rs);
        log.setStopOrder(rs.getStopOrder());
        log.setReachedAt(now);
        log.setSource(StopLogSource.MANUAL_DRIVER);

        TripStopLog savedLog;
        try {
            savedLog = stopLogRepository.saveAndFlush(log);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_ALREADY_REACHED",
                    "Stop #" + rs.getStopOrder() + " (" + stopName + ") is already marked reached.");
        }

        applyStopReachedToTrip(trip, rs, now);
        Trip savedTrip = tripRepository.save(trip);
        int reachedCount = (int) stopLogRepository.countByTripId(tripId);

        return new StopReachResponse(
                savedTrip.getId(),
                rs.getId(),
                stopName,
                rs.getStopOrder(),
                savedLog.getSource(),
                savedLog.getReachedAt(),
                savedTrip.getLastReachedStopOrder(),
                reachedCount,
                savedTrip.getCurrentDelayMin()
        );
    }

    @Transactional
    public TripTrackingResponse updateIncident(Long driverId, Long tripId, IncidentUpdateRequest req) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        if (trip.getStatus() == TripStatus.COMPLETED || trip.getStatus() == TripStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TRIP_ALREADY_CLOSED",
                    "Cannot update incident status on a " + trip.getStatus() + " trip.");
        }

        trip.setIncidentFlag(req.incidentFlag());
        if (req.incidentFlag() == IncidentFlag.NONE) {
            trip.setIncidentNote(null);
        } else {
            String note = req.incidentNote() == null ? null : req.incidentNote().trim();
            trip.setIncidentNote((note == null || note.isEmpty()) ? null : note);
        }

        Trip saved = tripRepository.save(trip);
        List<RouteStop> routeStops = routeStopRepository.findByRouteIdWithStopOrderByStopOrderAsc(saved.getRoute().getId());
        Map<Long, TripStopLog> logsByRouteStopId = loadLogsByRouteStopId(saved.getId());
        long boardedCount = boardingLogRepository.countByTripIdAndVoidedFalse(saved.getId());
        return buildTripTrackingResponse(
                saved, routeStops, logsByRouteStopId, boardedCount, true, null, Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public StudentLiveTrackingResponse getStudentLiveTracking(Long studentUserId) {
        User student = userRepository.findByIdWithStop(studentUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "Student account not found."));

        LocalDate today = LocalDate.now(IST);
        Instant now = Instant.now();
        StudentDailyPassStatus dailyPass = computeDailyPass(student.getId(), today);
        Stop assignedStop = student.getAssignedStop();

        if (assignedStop == null) {
            return new StudentLiveTrackingResponse(false, null, null, dailyPass, List.of());
        }

        List<RouteStop> matchedRouteStops = routeStopRepository.findByMasterStopIdWithActiveRoute(assignedStop.getId());
        if (matchedRouteStops.isEmpty()) {
            return new StudentLiveTrackingResponse(
                    true, assignedStop.getId(), assignedStop.getStopName(), dailyPass, List.of()
            );
        }

        Set<Long> eligibleRouteIds = new HashSet<>();
        for (RouteStop rs : matchedRouteStops) {
            eligibleRouteIds.add(rs.getRoute().getId());
        }

        List<Trip> trips = tripRepository.findByRouteIdInAndTripDateWithDetails(eligibleRouteIds, today);
        if (trips.isEmpty()) {
            return new StudentLiveTrackingResponse(
                    true, assignedStop.getId(), assignedStop.getStopName(), dailyPass, List.of()
            );
        }

        Map<Long, List<RouteStop>> stopsByRoute = loadRouteStopsByRouteIds(eligibleRouteIds);
        Map<Long, Map<Long, TripStopLog>> logsByTrip = loadStopLogsByTripIds(trips);
        Map<Long, Long> activeBoardedByTrip = loadActiveBoardedCounts(trips);

        List<StudentTripTrackingItem> items = trips.stream()
                .sorted(Comparator
                        .comparingInt((Trip t) -> statusPriority(t.getStatus()))
                        .thenComparing(Trip::getScheduledStartTime))
                .map(t -> buildStudentTripItem(
                        t,
                        stopsByRoute.getOrDefault(t.getRoute().getId(), List.of()),
                        logsByTrip.getOrDefault(t.getId(), Map.of()),
                        activeBoardedByTrip.getOrDefault(t.getId(), 0L),
                        assignedStop.getId(),
                        now
                ))
                .toList();

        return new StudentLiveTrackingResponse(
                true, assignedStop.getId(), assignedStop.getStopName(), dailyPass, items
        );
    }

    @Transactional(readOnly = true)
    public StudentRouteSearchResponse searchRoutesForStudent(Long studentUserId, String query) {
        User student = userRepository.findByIdWithStop(studentUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "Student account not found."));

        Stop assignedStop = student.getAssignedStop();
        Long assignedMasterStopId = assignedStop != null ? assignedStop.getId() : null;
        String cleanQuery = query == null ? "" : query.trim();
        String term = cleanQuery.toLowerCase(Locale.ROOT);

        List<Route> allRoutes = routeRepository.findByActiveTrueOrderByRouteCodeAsc();
        if (allRoutes.isEmpty()) {
            return new StudentRouteSearchResponse(
                    cleanQuery,
                    assignedMasterStopId,
                    assignedStop != null ? assignedStop.getStopName() : null,
                    List.of()
            );
        }

        List<Long> allRouteIds = allRoutes.stream().map(Route::getId).toList();
        Map<Long, List<RouteStop>> stopsByRoute = loadRouteStopsByRouteIds(allRouteIds);

        List<Route> matchingRoutes = allRoutes.stream()
                .filter(r -> {
                    if (term.isEmpty()) {
                        return true;
                    }
                    if (r.getRouteCode().toLowerCase(Locale.ROOT).contains(term)
                            || r.getRouteName().toLowerCase(Locale.ROOT).contains(term)) {
                        return true;
                    }
                    return stopsByRoute.getOrDefault(r.getId(), List.of()).stream()
                            .anyMatch(rs -> rs.getStop().getStopName().toLowerCase(Locale.ROOT).contains(term));
                })
                .toList();

        if (matchingRoutes.isEmpty()) {
            return new StudentRouteSearchResponse(
                    cleanQuery,
                    assignedMasterStopId,
                    assignedStop != null ? assignedStop.getStopName() : null,
                    List.of()
            );
        }

        LocalDate today = LocalDate.now(IST);
        Instant now = Instant.now();
        List<Long> matchingRouteIds = matchingRoutes.stream().map(Route::getId).toList();
        List<Trip> trips = tripRepository.findByRouteIdInAndTripDateWithDetails(matchingRouteIds, today);
        Map<Long, Map<Long, TripStopLog>> logsByTrip = loadStopLogsByTripIds(trips);
        Map<Long, Long> activeBoardedByTrip = loadActiveBoardedCounts(trips);

        Map<Long, List<Trip>> tripsByRoute = new LinkedHashMap<>();
        for (Trip t : trips) {
            tripsByRoute.computeIfAbsent(t.getRoute().getId(), k -> new ArrayList<>()).add(t);
        }

        List<StudentRouteSearchItem> routeItems = matchingRoutes.stream()
                .map(r -> {
                    List<RouteStop> routeStops = stopsByRoute.getOrDefault(r.getId(), List.of());
                    boolean eligible = assignedMasterStopId != null && routeStops.stream()
                            .anyMatch(rs -> rs.getStop().getId().equals(assignedMasterStopId));
                    List<String> stopNames = routeStops.stream()
                            .map(rs -> rs.getStop().getStopName())
                            .toList();

                    List<StudentTripTrackingItem> routeTrips = tripsByRoute.getOrDefault(r.getId(), List.of())
                            .stream()
                            .sorted(Comparator
                                    .comparingInt((Trip t) -> statusPriority(t.getStatus()))
                                    .thenComparing(Trip::getScheduledStartTime))
                            .map(t -> buildStudentTripItem(
                                    t,
                                    routeStops,
                                    logsByTrip.getOrDefault(t.getId(), Map.of()),
                                    activeBoardedByTrip.getOrDefault(t.getId(), 0L),
                                    assignedMasterStopId,
                                    now
                            ))
                            .toList();

                    return new StudentRouteSearchItem(
                            r.getId(),
                            r.getRouteCode(),
                            r.getRouteName(),
                            r.getDirection(),
                            eligible,
                            stopNames,
                            routeTrips
                    );
                })
                .sorted(Comparator
                        .comparing(StudentRouteSearchItem::eligibleForStudent).reversed()
                        .thenComparing(StudentRouteSearchItem::routeCode))
                .toList();

        return new StudentRouteSearchResponse(
                cleanQuery,
                assignedMasterStopId,
                assignedStop != null ? assignedStop.getStopName() : null,
                routeItems
        );
    }

    @Transactional(readOnly = true)
    public List<AdminLiveTripSummary> getAdminLiveTrips() {
        LocalDate today = LocalDate.now(IST);
        Instant now = Instant.now();
        List<Trip> trips = tripRepository.findByTripDateWithDetails(today);
        if (trips.isEmpty()) {
            return List.of();
        }

        Set<Long> routeIds = trips.stream().map(t -> t.getRoute().getId()).collect(Collectors.toSet());
        Map<Long, Integer> totalStopsByRoute = loadTotalStopCountsByRouteIds(routeIds);
        Map<Long, Integer> reachedStopsByTrip = loadReachedStopCountsByTripIds(trips);
        Map<Long, Long> activeBoardedByTrip = loadActiveBoardedCounts(trips);

        return trips.stream()
                .sorted(Comparator
                        .comparingInt((Trip t) -> statusPriority(t.getStatus()))
                        .thenComparing(Trip::getScheduledStartTime))
                .map(t -> {
                    Long secSincePing = t.getLastPingAt() == null
                            ? null
                            : Math.max(0L, Duration.between(t.getLastPingAt(), now).toSeconds());
                    return new AdminLiveTripSummary(
                            t.getId(),
                            t.getRoute().getId(),
                            t.getRoute().getRouteCode(),
                            t.getRoute().getRouteName(),
                            t.getDirection(),
                            t.isReplacement(),
                            t.getReplacedTrip() != null ? t.getReplacedTrip().getId() : null,
                            t.getBus().getBusNumber(),
                            t.getBus().getCapacity(),
                            activeBoardedByTrip.getOrDefault(t.getId(), 0L),
                            t.getDriver().getFullName(),
                            t.getTripDate(),
                            t.getScheduledStartTime(),
                            t.getStatus(),
                            t.getSignalStatus(),
                            t.getIncidentFlag(),
                            t.getIncidentNote(),
                            t.getLastLat(),
                            t.getLastLng(),
                            t.getLastPingAt(),
                            secSincePing,
                            t.getLastReachedStopOrder(),
                            reachedStopsByTrip.getOrDefault(t.getId(), 0),
                            totalStopsByRoute.getOrDefault(t.getRoute().getId(), 0),
                            t.getCurrentDelayMin()
                    );
                })
                .toList();
    }

    private StudentTripTrackingItem buildStudentTripItem(
            Trip trip,
            List<RouteStop> routeStops,
            Map<Long, TripStopLog> logsByRouteStopId,
            long activeBoardedCount,
            Long studentMasterStopId,
            Instant now
    ) {
        RouteStop matchedStop = (studentMasterStopId == null) ? null : routeStops.stream()
                .filter(rs -> rs.getStop().getId().equals(studentMasterStopId))
                .findFirst()
                .orElse(null);

        boolean eligible = matchedStop != null;
        boolean showOccupancy = shouldShowOccupancyToStudent(trip.getDirection(), trip.getStatus());

        TripTrackingResponse tracking = buildTripTrackingResponse(
                trip,
                routeStops,
                logsByRouteStopId,
                activeBoardedCount,
                showOccupancy,
                studentMasterStopId,
                now
        );

        Boolean busPassedStudentStop = null;
        LocalTime estimatedArrivalTime = null;
        Integer estimatedMinutesToStudentStop = null;

        if (matchedStop != null) {
            boolean stopReached = logsByRouteStopId.containsKey(matchedStop.getId());
            busPassedStudentStop = stopReached || trip.getLastReachedStopOrder() >= matchedStop.getStopOrder();

            boolean activeRun = trip.getStatus() == TripStatus.SCHEDULED
                    || trip.getStatus() == TripStatus.BOARDING
                    || trip.getStatus() == TripStatus.IN_TRANSIT;

            if (activeRun && !busPassedStudentStop) {
                Instant scheduledAtMyStop = scheduledInstantForStop(trip, matchedStop);
                Instant etaInstant = scheduledAtMyStop.plusSeconds(trip.getCurrentDelayMin() * 60L);
                estimatedArrivalTime = LocalDateTime.ofInstant(etaInstant, IST).toLocalTime();
                estimatedMinutesToStudentStop = (int) Math.max(0L, Duration.between(now, etaInstant).toMinutes());
            }
        }

        return new StudentTripTrackingItem(
                eligible,
                matchedStop != null ? matchedStop.getStopOrder() : null,
                busPassedStudentStop,
                estimatedArrivalTime,
                estimatedMinutesToStudentStop,
                tracking
        );
    }

    private TripTrackingResponse buildTripTrackingResponse(
            Trip trip,
            List<RouteStop> routeStops,
            Map<Long, TripStopLog> logsByRouteStopId,
            long activeBoardedCount,
            boolean showOccupancy,
            Long studentMasterStopId,
            Instant now
    ) {
        List<StopStatusResponse> stopResponses = routeStops.stream()
                .map(rs -> {
                    Stop master = rs.getStop();
                    TripStopLog log = logsByRouteStopId.get(rs.getId());
                    LocalTime scheduledArr = LocalDateTime
                            .ofInstant(scheduledInstantForStop(trip, rs), IST)
                            .toLocalTime();
                    return new StopStatusResponse(
                            rs.getId(),
                            master.getId(),
                            master.getStopName(),
                            rs.getStopOrder(),
                            master.getLatitude(),
                            master.getLongitude(),
                            rs.getGeofenceRadiusM(),
                            rs.getScheduledOffsetMin(),
                            scheduledArr,
                            log != null,
                            log != null ? log.getReachedAt() : null,
                            log != null ? log.getSource() : null,
                            studentMasterStopId != null && studentMasterStopId.equals(master.getId())
                    );
                })
                .toList();

        Long secSincePing = trip.getLastPingAt() == null
                ? null
                : Math.max(0L, Duration.between(trip.getLastPingAt(), now).toSeconds());

        int capacity = trip.getBus().getCapacity();
        Long exposedBoarded = showOccupancy ? activeBoardedCount : null;
        Integer exposedSeatsAvailable = showOccupancy ? (int) Math.max(0L, capacity - activeBoardedCount) : null;

        return new TripTrackingResponse(
                trip.getId(),
                trip.getRoute().getId(),
                trip.getRoute().getRouteCode(),
                trip.getRoute().getRouteName(),
                trip.getDirection(),
                trip.isReplacement(),
                trip.getReplacedTrip() != null ? trip.getReplacedTrip().getId() : null,
                trip.getBus().getId(),
                trip.getBus().getBusNumber(),
                capacity,
                showOccupancy,
                exposedBoarded,
                exposedSeatsAvailable,
                trip.getDriver().getId(),
                trip.getDriver().getFullName(),
                trip.getTripDate(),
                trip.getScheduledStartTime(),
                trip.getStatus(),
                trip.getSignalStatus(),
                trip.getIncidentFlag(),
                trip.getIncidentNote(),
                trip.getLastLat(),
                trip.getLastLng(),
                trip.getLastPingAt(),
                secSincePing,
                trip.getLastReachedStopOrder(),
                logsByRouteStopId.size(),
                routeStops.size(),
                trip.getCurrentDelayMin(),
                stopResponses
        );
    }

    private StudentDailyPassStatus computeDailyPass(Long studentId, LocalDate today) {
        List<BoardingLog> logs = boardingLogRepository.findByStudentIdAndTripDate(studentId, today);
        boolean inboundUsed = logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.INBOUND && !b.isVoided());
        boolean inboundRefunded = !inboundUsed && logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.INBOUND && b.isVoided());
        boolean outboundUsed = logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.OUTBOUND && !b.isVoided());
        boolean outboundRefunded = !outboundUsed && logs.stream()
                .anyMatch(b -> b.getDirection() == TripDirection.OUTBOUND && b.isVoided());
        return new StudentDailyPassStatus(inboundUsed, inboundRefunded, outboundUsed, outboundRefunded);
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

    private static void ensureInTransit(Trip trip) {
        if (trip.getStatus() != TripStatus.IN_TRANSIT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TRIP_NOT_IN_TRANSIT",
                    "Tracking updates are only allowed while trip status is IN_TRANSIT (current: "
                            + trip.getStatus() + ").");
        }
    }

    private Map<Long, TripStopLog> loadLogsByRouteStopId(Long tripId) {
        Map<Long, TripStopLog> map = new HashMap<>();
        for (TripStopLog log : stopLogRepository.findByTripIdWithStopOrderByStopOrderAsc(tripId)) {
            map.put(log.getStop().getId(), log);
        }
        return map;
    }

    private Map<Long, List<RouteStop>> loadRouteStopsByRouteIds(Collection<Long> routeIds) {
        if (routeIds.isEmpty()) {
            return Map.of();
        }
        return routeStopRepository.findByRouteIdInWithStopOrdered(routeIds).stream()
                .collect(Collectors.groupingBy(rs -> rs.getRoute().getId()));
    }

    private Map<Long, Map<Long, TripStopLog>> loadStopLogsByTripIds(List<Trip> trips) {
        if (trips.isEmpty()) {
            return Map.of();
        }
        List<Long> tripIds = trips.stream().map(Trip::getId).toList();
        Map<Long, Map<Long, TripStopLog>> byTrip = new HashMap<>();
        for (TripStopLog log : stopLogRepository.findByTripIdInWithStopOrderByStopOrderAsc(tripIds)) {
            byTrip.computeIfAbsent(log.getTrip().getId(), k -> new HashMap<>())
                    .put(log.getStop().getId(), log);
        }
        return byTrip;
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

    private Map<Long, Integer> loadTotalStopCountsByRouteIds(Collection<Long> routeIds) {
        if (routeIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : routeStopRepository.countByRouteIds(routeIds)) {
            counts.put((Long) row[0], ((Long) row[1]).intValue());
        }
        return counts;
    }

    private Map<Long, Integer> loadReachedStopCountsByTripIds(List<Trip> trips) {
        if (trips.isEmpty()) {
            return Map.of();
        }
        List<Long> tripIds = trips.stream().map(Trip::getId).toList();
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : stopLogRepository.countByTripIds(tripIds)) {
            counts.put((Long) row[0], ((Long) row[1]).intValue());
        }
        return counts;
    }

    /**
     * Updates highest reached stop order and recalculates delay ONLY when advancing
     * to a further stop so backfilling a skipped earlier stop never corrupts delay.
     */
    private void applyStopReachedToTrip(Trip trip, RouteStop stop, Instant reachedAt) {
        if (stop.getStopOrder() > trip.getLastReachedStopOrder()) {
            trip.setLastReachedStopOrder(stop.getStopOrder());
            Instant scheduledAt = scheduledInstantForStop(trip, stop);
            long delayMin = Duration.between(scheduledAt, reachedAt).toMinutes();
            trip.setCurrentDelayMin((int) Math.max(0L, delayMin));
        }
    }

    private static Instant scheduledInstantForStop(Trip trip, RouteStop stop) {
        return ZonedDateTime.of(trip.getTripDate(), trip.getScheduledStartTime(), IST)
                .plusMinutes(stop.getScheduledOffsetMin())
                .toInstant();
    }

    static boolean shouldShowOccupancyToStudent(TripDirection direction, TripStatus status) {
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