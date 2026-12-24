package com.campusbus.boarding;

import com.campusbus.common.entity.BoardingLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BoardingLogRepository extends JpaRepository<BoardingLog, Long> {

    boolean existsByTripIdAndStudentId(Long tripId, Long studentId);

    long countByTripId(Long tripId);

    @Query("""
            SELECT b FROM BoardingLog b
            JOIN FETCH b.student
            WHERE b.trip.id = :tripId
            ORDER BY b.boardedAt DESC
            """)
    List<BoardingLog> findByTripIdWithStudentOrderByBoardedAtDesc(@Param("tripId") Long tripId);
}