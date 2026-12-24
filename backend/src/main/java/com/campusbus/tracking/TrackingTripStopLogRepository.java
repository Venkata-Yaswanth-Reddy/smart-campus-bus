package com.campusbus.tracking;

import com.campusbus.common.entity.TripStopLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TrackingTripStopLogRepository extends JpaRepository<TripStopLog, Long> {

    boolean existsByTripIdAndStopId(Long tripId, Long stopId);

    long countByTripId(Long tripId);

    @Query("""
            SELECT l FROM TripStopLog l
            JOIN FETCH l.stop
            WHERE l.trip.id = :tripId
            ORDER BY l.stopOrder ASC
            """)
    List<TripStopLog> findByTripIdWithStopOrderByStopOrderAsc(@Param("tripId") Long tripId);
}