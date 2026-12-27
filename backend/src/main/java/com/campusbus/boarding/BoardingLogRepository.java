package com.campusbus.boarding;

import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.enums.TripDirection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface BoardingLogRepository extends JpaRepository<BoardingLog, Long> {

    boolean existsByTripIdAndStudentIdAndVoidedFalse(Long tripId, Long studentId);

    boolean existsByStudentIdAndTripDateAndDirectionAndVoidedFalse(
            Long studentId,
            LocalDate tripDate,
            TripDirection direction
    );

    long countByTripIdAndVoidedFalse(Long tripId);

    @Query("""
            SELECT b.trip.id, COUNT(b.id)
            FROM BoardingLog b
            WHERE b.trip.id IN :tripIds AND b.voided = false
            GROUP BY b.trip.id
            """)
    List<Object[]> countActiveByTripIds(@Param("tripIds") Collection<Long> tripIds);

    @Query("""
            SELECT b FROM BoardingLog b
            JOIN FETCH b.student
            WHERE b.trip.id = :tripId
            ORDER BY b.boardedAt DESC
            """)
    List<BoardingLog> findByTripIdWithStudentOrderByBoardedAtDesc(@Param("tripId") Long tripId);
}