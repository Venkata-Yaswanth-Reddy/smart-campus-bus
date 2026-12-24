package com.campusbus.tracking;

import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Trip;
import com.campusbus.common.entity.TripStopLog;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.StopLogSource;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TrackingService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final TrackingTripRepository tripRepository;
    private final TrackingRouteStopRepository routeStopRepository;
    private final TrackingTripStopLogRepository stopLogRepository;
    private final TrackingUserRepository userRepository;

    public TrackingService(
            TrackingTripRepository tripRepository,
            TrackingRouteStopRepository routeStopRepository,
            TrackingTripStopLogRepository stopLogRepository,
            TrackingUserRepository userRepository
    ) {
        this.tripRepository = tripRepository;
        this.routeStopRepository = routeStopRepository;
        this.stopLogRepository = stopLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public TripTrackingResponse getDriverTripTracking(Long driverId, Long tripId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        return buildTripTrackingResponse(trip, null, Instant.now());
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

        List<RouteStop> stops = routeStopRepository.findByRouteIdOrderByStopOrderAsc(trip.getRoute().getId());
        Map<Long, TripStopLog> logsByStopId = loadLogsByStopId(trip.getId());
        List<String> autoReachedStopNames = new ArrayList<>();

        for (RouteStop stop : stops) {
            if (logsByStopId.containsKey(stop.getId())) {
                continue;
            }
            double distMeters = GeoUtils.haversineMeters(
                    req.lat(), req.lng(), stop.getLatitude(), stop.getLongitude()
            );
            if (distMeters <= stop.getGeofenceRadiusM()) {
                TripStopLog log = new TripStopLog();
                log.setTrip(trip);
                log.setStop(stop);
                log.setStopOrder(stop.getStopOrder());
                log.setReachedAt(now);
                log.setSource(StopLogSource.AUTO_GPS);
                stopLogRepository.save(log);
                logsByStopId.put(stop.getId(), log);

                applyStopReachedToTrip(trip, stop, now);
                autoReachedStopNames.add(stop.getStopName());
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
                saved.getCurrentDelayMin(),
                autoReachedStopNames
        );
    }

    @Transactional
    public StopReachResponse markStopReachedManual(Long driverId, Long tripId, Long stopId) {
        Trip trip = loadOwnedTrip(driverId, tripId);
        ensureInTransit(trip);

        RouteStop stop = routeStopRepository.findByIdAndRouteId(stopId, trip.getRoute().getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STOP_FOR_ROUTE",
                        "Stop does not belong to this trip's route."));

        if (stopLogRepository.existsByTripIdAndStopId(tripId, stopId)) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_ALREADY_REACHED",
                    "Stop #" + stop.getStopOrder() + " (" + stop.getStopName() + ") is already marked reached.");
        }

        Instant now = Instant.now();
        TripStopLog log = new TripStopLog();
        log.setTrip(trip);
        log.setStop(stop);
        log.setStopOrder(stop.getStopOrder());
        log.setReachedAt(now);
        log.setSource(StopLogSource.MANUAL_DRIVER);

        TripStopLog savedLog;
        try {
            savedLog = stopLogRepository.saveAndFlush(log);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "STOP_ALREADY_REACHED",
                    "Stop #" + stop.getStopOrder() + " (" + stop.getStopName() + ") is already marked reached.");
        }

        applyStopReachedToTrip(trip, stop, now);
        Trip savedTrip = tripRepository.save(trip);

        return new StopReachResponse(
                savedTrip.getId(),
                stop.getId(),
                stop.getStopName(),
                stop.getStopOrder(),
                savedLog.getSource(),
                savedLog.getReachedAt(),
                savedTrip.getLastReachedStopOrder(),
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
        return buildTripTrackingResponse(saved, null, Instant.now());
    }

    @Transactional(readOnly = true)
    public StudentLiveTrackingResponse getStudentLiveTracking(Long studentUserId) {
        User student = userRepository.findByIdWithRouteAndStop(studentUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "Student account not found."));

        if (student.getAssignedRoute() == null) {
            return new StudentLiveTrackingResponse(
                    false, null, null, null, null, null, null, null, null, null
            );
        }

        Long routeId = student.getAssignedRoute().getId();
        RouteStop myStop = student.getAssignedStop();
        LocalDate today = LocalDate.now(IST);
        Instant now = Instant.now();

        List<Trip> todayTrips = tripRepository.findByRouteIdAndTripDateWithDetails(routeId, today);
        Trip activeTrip = todayTrips.stream()
                .min(Comparator
                        .comparingInt((Trip t) -> statusPriority(t.getStatus()))
                        .thenComparing(Trip::getScheduledStartTime))
                .orElse(null);

        if (activeTrip == null) {
            return new StudentLiveTrackingResponse(
                    true,
                    student.getAssignedRoute().getRouteCode(),
                    student.getAssignedRoute().getRouteName(),
                    myStop != null ? myStop.getId() : null,
                    myStop != null ? myStop.getStopName() : null,
                    myStop != null ? myStop.getStopOrder() : null,
                    null,
                    null,
                    null,
                    null
            );
        }

        TripTrackingResponse tracking = buildTripTrackingResponse(
                activeTrip,
                myStop != null ? myStop.getId() : null,
                now
        );

        Boolean busPassedStudentStop = null;
        LocalTime estimatedArrivalTime = null;
        Integer estimatedMinutesToStudentStop = null;

        if (myStop != null) {
            boolean stopReached = tracking.stops().stream()
                    .anyMatch(s -> s.stopId().equals(myStop.getId()) && s.reached());
            busPassedStudentStop = stopReached || activeTrip.getLastReachedStopOrder() >= myStop.getStopOrder();

            boolean activeRun = activeTrip.getStatus() == TripStatus.SCHEDULED
                    || activeTrip.getStatus() == TripStatus.BOARDING
                    || activeTrip.getStatus() == TripStatus.IN_TRANSIT;

            if (activeRun && !busPassedStudentStop) {
                Instant scheduledAtMyStop = scheduledInstantForStop(activeTrip, myStop);
                Instant etaInstant = scheduledAtMyStop.plusSeconds(activeTrip.getCurrentDelayMin() * 60L);
                estimatedArrivalTime = LocalDateTime.ofInstant(etaInstant, IST).toLocalTime();
                estimatedMinutesToStudentStop = (int) Math.max(0L, Duration.between(now, etaInstant).toMinutes());
            }
        }

        return new StudentLiveTrackingResponse(
                true,
                student.getAssignedRoute().getRouteCode(),
                student.getAssignedRoute().getRouteName(),
                myStop != null ? myStop.getId() : null,
                myStop != null ? myStop.getStopName() : null,
                myStop != null ? myStop.getStopOrder() : null,
                tracking,
                busPassedStudentStop,
                estimatedArrivalTime,
                estimatedMinutesToStudentStop
        );
    }

    @Transactional(readOnly = true)
    public List<AdminLiveTripSummary> getAdminLiveTrips() {
        LocalDate today = LocalDate.now(IST);
        Instant now = Instant.now();
        List<Trip> trips = tripRepository.findByTripDateWithDetails(today);

        return trips.stream()
                .sorted(Comparator
                        .comparingInt((Trip t) -> statusPriority(t.getStatus()))
                        .thenComparing(Trip::getScheduledStartTime))
                .map(t -> {
                    int totalStops = (int) routeStopRepository.countByRouteId(t.getRoute().getId());
                    int reachedCount = (int) stopLogRepository.countByTripId(t.getId());
                    Long secSincePing = t.getLastPingAt() == null
                            ? null
                            : Math.max(0L, Duration.between(t.getLastPingAt(), now).toSeconds());
                    return new AdminLiveTripSummary(
                            t.getId(),
                            t.getRoute().getId(),
                            t.getRoute().getRouteCode(),
                            t.getRoute().getRouteName(),
                            t.getBus().getBusNumber(),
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
                            reachedCount,
                            totalStops,
                            t.getCurrentDelayMin()
                    );
                })
                .toList();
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

    private Map<Long, TripStopLog> loadLogsByStopId(Long tripId) {
        Map<Long, TripStopLog> map = new HashMap<>();
        for (TripStopLog log : stopLogRepository.findByTripIdWithStopOrderByStopOrderAsc(tripId)) {
            map.put(log.getStop().getId(), log);
        }
        return map;
    }

    private void applyStopReachedToTrip(Trip trip, RouteStop stop, Instant reachedAt) {
        if (stop.getStopOrder() > trip.getLastReachedStopOrder()) {
            trip.setLastReachedStopOrder(stop.getStopOrder());
        }
        Instant scheduledAt = scheduledInstantForStop(trip, stop);
        long delayMin = Duration.between(scheduledAt, reachedAt).toMinutes();
        // Early arrivals clamp delay to 0 minutes
        trip.setCurrentDelayMin((int) Math.max(0L, delayMin));
    }

    private static Instant scheduledInstantForStop(Trip trip, RouteStop stop) {
        return ZonedDateTime.of(trip.getTripDate(), trip.getScheduledStartTime(), IST)
                .plusMinutes(stop.getScheduledOffsetMin())
                .toInstant();
    }

    private TripTrackingResponse buildTripTrackingResponse(Trip trip, Long studentStopId, Instant now) {
        List<RouteStop> stops = routeStopRepository.findByRouteIdOrderByStopOrderAsc(trip.getRoute().getId());
        Map<Long, TripStopLog> logsByStopId = loadLogsByStopId(trip.getId());

        List<StopStatusResponse> stopResponses = stops.stream()
                .map(s -> {
                    TripStopLog log = logsByStopId.get(s.getId());
                    LocalTime scheduledArr = LocalDateTime
                            .ofInstant(scheduledInstantForStop(trip, s), IST)
                            .toLocalTime();
                    return new StopStatusResponse(
                            s.getId(),
                            s.getStopName(),
                            s.getStopOrder(),
                            s.getLatitude(),
                            s.getLongitude(),
                            s.getGeofenceRadiusM(),
                            s.getScheduledOffsetMin(),
                            scheduledArr,
                            log != null,
                            log != null ? log.getReachedAt() : null,
                            log != null ? log.getSource() : null,
                            studentStopId != null && studentStopId.equals(s.getId())
                    );
                })
                .toList();

        Long secSincePing = trip.getLastPingAt() == null
                ? null
                : Math.max(0L, Duration.between(trip.getLastPingAt(), now).toSeconds());

        return new TripTrackingResponse(
                trip.getId(),
                trip.getRoute().getId(),
                trip.getRoute().getRouteCode(),
                trip.getRoute().getRouteName(),
                trip.getBus().getId(),
                trip.getBus().getBusNumber(),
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
                stops.size(),
                trip.getCurrentDelayMin(),
                stopResponses
        );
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