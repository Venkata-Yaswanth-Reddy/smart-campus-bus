package com.campusbus.admin;

import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.enums.BoardingMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AdminBoardingLogRepository extends JpaRepository<BoardingLog, Long> {

    @Query("""
            SELECT b FROM BoardingLog b
            JOIN FETCH b.student
            WHERE b.trip.id = :tripId
            ORDER BY b.boardedAt DESC
            """)
    List<BoardingLog> findByTripIdWithStudent(@Param("tripId") Long tripId);

    @Query("""
            SELECT b FROM BoardingLog b
            JOIN FETCH b.student
            WHERE b.trip.id = :tripId AND b.method = :method
            ORDER BY b.boardedAt DESC
            """)
    List<BoardingLog> findByTripIdAndMethodWithStudent(
            @Param("tripId") Long tripId,
            @Param("method") BoardingMethod method
    );
}