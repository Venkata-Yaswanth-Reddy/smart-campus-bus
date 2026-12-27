package com.campusbus.admin;

import com.campusbus.common.entity.BoardingLog;
import com.campusbus.common.enums.BoardingMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface AdminBoardingLogRepository extends JpaRepository<BoardingLog, Long> {

    long countByTripIdAndVoidedFalse(Long tripId);

    @Query("""
            SELECT b.trip.id, COUNT(b.id)
            FROM BoardingLog b
            WHERE b.trip.id IN :tripIds AND b.voided = false
            GROUP BY b.trip.id
            """)
    List<Object[]> countActiveByTripIds(@Param("tripIds") Collection<Long> tripIds);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE BoardingLog b
            SET b.voided = true,
                b.voidedAt = :voidedAt,
                b.voidReason = :voidReason
            WHERE b.trip.id = :tripId AND b.voided = false
            """)
    int voidActiveByTripId(
            @Param("tripId") Long tripId,
            @Param("voidedAt") Instant voidedAt,
            @Param("voidReason") String voidReason
    );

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

    List<BoardingLog> findByStudentIdAndTripDate(Long studentId, LocalDate tripDate);
}