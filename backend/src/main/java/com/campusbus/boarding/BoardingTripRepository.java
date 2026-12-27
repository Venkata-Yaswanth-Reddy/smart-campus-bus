package com.campusbus.boarding;

import com.campusbus.common.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BoardingTripRepository extends JpaRepository<Trip, Long> {

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            LEFT JOIN FETCH t.replacedTrip
            WHERE t.driver.id = :driverId AND t.tripDate = :tripDate
            ORDER BY t.scheduledStartTime ASC
            """)
    List<Trip> findDriverTripsForDate(@Param("driverId") Long driverId, @Param("tripDate") LocalDate tripDate);

    @Query("""
            SELECT t FROM Trip t
            JOIN FETCH t.route
            JOIN FETCH t.bus
            JOIN FETCH t.driver
            LEFT JOIN FETCH t.replacedTrip
            WHERE t.id = :tripId
            """)
    Optional<Trip> findByIdWithDetails(@Param("tripId") Long tripId);
}