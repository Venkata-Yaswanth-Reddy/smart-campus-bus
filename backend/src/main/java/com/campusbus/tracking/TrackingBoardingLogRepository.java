package com.campusbus.tracking;

import com.campusbus.common.entity.BoardingLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface TrackingBoardingLogRepository extends JpaRepository<BoardingLog, Long> {

    long countByTripIdAndVoidedFalse(Long tripId);

    @Query("""
            SELECT b.trip.id, COUNT(b.id)
            FROM BoardingLog b
            WHERE b.trip.id IN :tripIds AND b.voided = false
            GROUP BY b.trip.id
            """)
    List<Object[]> countActiveByTripIds(@Param("tripIds") Collection<Long> tripIds);

    List<BoardingLog> findByStudentIdAndTripDate(Long studentId, LocalDate tripDate);
}