package com.campusbus.tracking;

import com.campusbus.common.entity.Bus;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.Stop;
import com.campusbus.common.entity.Trip;
import com.campusbus.common.entity.TripStopLog;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.TripStatus;
import com.campusbus.tracking.TrackingDtos.StopReachResponse;
import com.campusbus.tracking.TrackingDtos.StudentLiveTrackingResponse;
import com.campusbus.tracking.TrackingDtos.StudentTripTrackingItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrackingServiceTest {

    @Mock private TrackingTripRepository tripRepository;
    @Mock private TrackingRouteRepository routeRepository;
    @Mock private TrackingRouteStopRepository routeStopRepository;
    @Mock private TrackingTripStopLogRepository stopLogRepository;
    @Mock private TrackingBoardingLogRepository boardingLogRepository;
    @Mock private TrackingUserRepository userRepository;

    private TrackingService trackingService;

    @BeforeEach
    void setUp() {
        trackingService = new TrackingService(
                tripRepository,
                routeRepository,
                routeStopRepository,
                stopLogRepository,
                boardingLogRepository,
                userRepository
        );
    }

    @Test
    void outOfOrderStopReachDoesNotOverwriteCurrentDelay() {
        User driver = new User();
        driver.setId(2L);
        driver.setFullName("Ramesh");

        Route route = new Route();
        route.setId(1L);
        route.setRouteCode("VJA-01-IN");
        route.setDirection(TripDirection.INBOUND);

        Bus bus = new Bus();
        bus.setId(1L);
        bus.setBusNumber("AP26SEP2007");
        bus.setCapacity(45);

        Trip trip = new Trip();
        trip.setId(10L);
        trip.setRoute(route);
        trip.setBus(bus);
        trip.setDriver(driver);
        trip.setDirection(TripDirection.INBOUND);
        trip.setTripDate(LocalDate.of(2026, 12, 27));
        trip.setScheduledStartTime(LocalTime.of(7, 30));
        trip.setStatus(TripStatus.IN_TRANSIT);
        trip.setLastReachedStopOrder(3);
        trip.setCurrentDelayMin(12);

        Stop master = new Stop();
        master.setId(20L);
        master.setStopName("Varadhi");
        master.setLatitude(16.4926);
        master.setLongitude(80.6164);

        RouteStop skippedStop = new RouteStop();
        skippedStop.setId(200L);
        skippedStop.setRoute(route);
        skippedStop.setStop(master);
        skippedStop.setStopOrder(2);
        skippedStop.setScheduledOffsetMin(12);

        when(tripRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(trip));
        when(routeStopRepository.findByIdAndRouteIdWithStop(200L, 1L)).thenReturn(Optional.of(skippedStop));
        when(stopLogRepository.existsByTripIdAndStopId(10L, 200L)).thenReturn(false);
        when(stopLogRepository.saveAndFlush(any(TripStopLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tripRepository.save(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stopLogRepository.countByTripId(10L)).thenReturn(2L);

        StopReachResponse res = trackingService.markStopReachedManual(2L, 10L, 200L);

        assertEquals(3, res.lastReachedStopOrder());
        assertEquals(12, res.currentDelayMin());
        assertEquals(2, res.stopsReachedCount());
    }

    @Test
    void outboundInTransitHidesOccupancyWhileInboundInTransitAndOutboundBoardingShowIt() {
        Stop mangalagiri = new Stop();
        mangalagiri.setId(4L);
        mangalagiri.setStopName("Mangalagiri");
        mangalagiri.setLatitude(16.4307);
        mangalagiri.setLongitude(80.5681);

        User student = new User();
        student.setId(99L);
        student.setAssignedStop(mangalagiri);

        User driver = new User();
        driver.setId(2L);
        driver.setFullName("Ramesh");

        Bus bus = new Bus();
        bus.setId(1L);
        bus.setBusNumber("AP26SEP2007");
        bus.setCapacity(45);

        Route inRoute = new Route();
        inRoute.setId(1L);
        inRoute.setRouteCode("VJA-01-IN");
        inRoute.setRouteName("Vijayawada Morning");
        inRoute.setDirection(TripDirection.INBOUND);

        Route outRoute = new Route();
        outRoute.setId(2L);
        outRoute.setRouteCode("VJA-01-OUT");
        outRoute.setRouteName("Vijayawada Evening");
        outRoute.setDirection(TripDirection.OUTBOUND);

        RouteStop inStop = new RouteStop();
        inStop.setId(101L);
        inStop.setRoute(inRoute);
        inStop.setStop(mangalagiri);
        inStop.setStopOrder(4);
        inStop.setScheduledOffsetMin(32);

        RouteStop outStop = new RouteStop();
        outStop.setId(201L);
        outStop.setRoute(outRoute);
        outStop.setStop(mangalagiri);
        outStop.setStopOrder(2);
        outStop.setScheduledOffsetMin(20);

        Trip inboundTransit = buildTrip(1L, inRoute, bus, driver, TripDirection.INBOUND, TripStatus.IN_TRANSIT, LocalTime.of(7, 30));
        Trip outboundTransit = buildTrip(2L, outRoute, bus, driver, TripDirection.OUTBOUND, TripStatus.IN_TRANSIT, LocalTime.of(17, 0));
        Trip outboundBoarding = buildTrip(3L, outRoute, bus, driver, TripDirection.OUTBOUND, TripStatus.BOARDING, LocalTime.of(17, 30));

        when(userRepository.findByIdWithStop(99L)).thenReturn(Optional.of(student));
        when(boardingLogRepository.findByStudentIdAndTripDate(eq(99L), any(LocalDate.class))).thenReturn(List.of());
        when(routeStopRepository.findByMasterStopIdWithActiveRoute(4L)).thenReturn(List.of(inStop, outStop));
        when(tripRepository.findByRouteIdInAndTripDateWithDetails(any(), any(LocalDate.class)))
                .thenReturn(List.of(inboundTransit, outboundTransit, outboundBoarding));
        when(routeStopRepository.findByRouteIdInWithStopOrdered(any())).thenReturn(List.of(inStop, outStop));
        when(stopLogRepository.findByTripIdInWithStopOrderByStopOrderAsc(any())).thenReturn(List.of());
        when(boardingLogRepository.countActiveByTripIds(any())).thenReturn(List.of(
                new Object[]{1L, 20L},
                new Object[]{2L, 40L},
                new Object[]{3L, 15L}
        ));

        StudentLiveTrackingResponse res = trackingService.getStudentLiveTracking(99L);

        assertTrue(res.hasAssignedStop());
        assertEquals(3, res.myTrips().size());

        StudentTripTrackingItem inItem = res.myTrips().stream().filter(i -> i.trip().tripId().equals(1L)).findFirst().orElseThrow();
        StudentTripTrackingItem outTransitItem = res.myTrips().stream().filter(i -> i.trip().tripId().equals(2L)).findFirst().orElseThrow();
        StudentTripTrackingItem outBoardingItem = res.myTrips().stream().filter(i -> i.trip().tripId().equals(3L)).findFirst().orElseThrow();

        assertTrue(inItem.trip().showOccupancy());
        assertEquals(20L, inItem.trip().boardedCount());
        assertEquals(25, inItem.trip().seatsAvailable());

        assertFalse(outTransitItem.trip().showOccupancy());
        assertNull(outTransitItem.trip().boardedCount());
        assertNull(outTransitItem.trip().seatsAvailable());

        assertTrue(outBoardingItem.trip().showOccupancy());
        assertEquals(15L, outBoardingItem.trip().boardedCount());
        assertEquals(30, outBoardingItem.trip().seatsAvailable());
    }

    private static Trip buildTrip(
            Long id, Route route, Bus bus, User driver,
            TripDirection direction, TripStatus status, LocalTime startTime
    ) {
        Trip t = new Trip();
        t.setId(id);
        t.setRoute(route);
        t.setBus(bus);
        t.setDriver(driver);
        t.setDirection(direction);
        t.setTripDate(LocalDate.of(2026, 12, 27));
        t.setScheduledStartTime(startTime);
        t.setStatus(status);
        t.setSignalStatus(SignalStatus.OK);
        t.setIncidentFlag(IncidentFlag.NONE);
        t.setLastReachedStopOrder(0);
        t.setCurrentDelayMin(0);
        return t;
    }
}