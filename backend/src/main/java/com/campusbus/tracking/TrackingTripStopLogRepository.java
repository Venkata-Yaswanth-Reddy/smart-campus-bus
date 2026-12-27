package com.campusbus.tracking;

import com.campusbus.common.entity.TripStopLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TrackingTripStopLogRepository extends JpaRepository<TripStopLog, Long> {

    boolean existsByTripIdAndStopId(Long tripId, Long routeStopId);

    long countByTripId(Long tripId);

    @Query("""
            SELECT l.trip.id, COUNT(l.id)
            FROM TripStopLog l
            WHERE l.trip.id IN :tripIds
            GROUP BY l.trip.id
            """)
    List<Object[]> countByTripIds(@Param("tripIds") Collection<Long> tripIds);

    @Query("""
            SELECT l FROM TripStopLog l
            JOIN FETCH l.stop
            WHERE l.trip.id = :tripId
            ORDER BY l.stopOrder ASC
            """)
    List<TripStopLog> findByTripIdWithStopOrderByStopOrderAsc(@Param("tripId") Long tripId);

    @Query("""
            SELECT l FROM TripStopLog l
            JOIN FETCH l.stop
            WHERE l.trip.id IN :tripIds
            ORDER BY l.trip.id ASC, l.stopOrder ASC
            """)
    List<TripStopLog> findByTripIdInWithStopOrderByStopOrderAsc(@Param("tripIds") Collection<Long> tripIds);
}