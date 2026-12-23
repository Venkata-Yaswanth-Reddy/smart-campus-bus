package com.campusbus.admin;

import com.campusbus.common.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AdminTripRepository extends JpaRepository<Trip, Long> {

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            WHERE t.id = :id
            """)
    Optional<Trip> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            ORDER BY t.tripDate DESC, t.scheduledStartTime ASC
            """)
    List<Trip> findAllWithDetails();

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            WHERE t.tripDate = :tripDate
            ORDER BY t.scheduledStartTime ASC
            """)
    List<Trip> findByTripDateWithDetails(@Param("tripDate") LocalDate tripDate);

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
}