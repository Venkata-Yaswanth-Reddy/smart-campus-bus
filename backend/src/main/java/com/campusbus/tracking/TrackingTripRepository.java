package com.campusbus.tracking;

import com.campusbus.common.entity.Trip;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TrackingTripRepository extends JpaRepository<Trip, Long> {

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            WHERE t.id = :tripId
            """)
    Optional<Trip> findByIdWithDetails(@Param("tripId") Long tripId);

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            WHERE t.route.id = :routeId AND t.tripDate = :tripDate
            ORDER BY t.scheduledStartTime ASC
            """)
    List<Trip> findByRouteIdAndTripDateWithDetails(
            @Param("routeId") Long routeId,
            @Param("tripDate") LocalDate tripDate
    );

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            WHERE t.tripDate = :tripDate
            ORDER BY t.scheduledStartTime ASC
            """)
    List<Trip> findByTripDateWithDetails(@Param("tripDate") LocalDate tripDate);

    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE Trip t
            SET t.signalStatus = :lostStatus
            WHERE t.status = :inTransitStatus
              AND t.signalStatus = :okStatus
              AND t.lastPingAt IS NOT NULL
              AND t.lastPingAt < :cutoff
            """)
    int markStaleTripsSignalLost(
            @Param("inTransitStatus") TripStatus inTransitStatus,
            @Param("okStatus") SignalStatus okStatus,
            @Param("lostStatus") SignalStatus lostStatus,
            @Param("cutoff") Instant cutoff
    );
}