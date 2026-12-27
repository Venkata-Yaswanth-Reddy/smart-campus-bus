package com.campusbus.admin;

import com.campusbus.common.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AdminTripRepository extends JpaRepository<Trip, Long> {

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            LEFT JOIN FETCH t.replacedTrip
            WHERE t.id = :id
            """)
    Optional<Trip> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            LEFT JOIN FETCH t.replacedTrip
            ORDER BY t.tripDate DESC, t.scheduledStartTime ASC
            """)
    List<Trip> findAllWithDetails();

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            LEFT JOIN FETCH t.replacedTrip
            WHERE t.tripDate = :tripDate
            ORDER BY t.scheduledStartTime ASC
            """)
    List<Trip> findByTripDateWithDetails(@Param("tripDate") LocalDate tripDate);

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            LEFT JOIN FETCH t.replacedTrip
            WHERE t.route.id IN :routeIds AND t.tripDate = :tripDate
            ORDER BY t.scheduledStartTime ASC
            """)
    List<Trip> findByRouteIdInAndTripDateWithDetails(
            @Param("routeIds") Collection<Long> routeIds,
            @Param("tripDate") LocalDate tripDate
    );
}