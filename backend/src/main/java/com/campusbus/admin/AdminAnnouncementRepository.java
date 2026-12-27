package com.campusbus.admin;

import com.campusbus.common.entity.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface AdminAnnouncementRepository extends JpaRepository<Announcement, Long> {

    @Query("""
            SELECT a FROM Announcement a
            LEFT JOIN FETCH a.route
            JOIN FETCH a.createdBy
            ORDER BY a.createdAt DESC
            """)
    List<Announcement> findAllWithDetails();

    @Query("""
            SELECT a FROM Announcement a
            LEFT JOIN FETCH a.route
            JOIN FETCH a.createdBy
            WHERE (a.expiresAt IS NULL OR a.expiresAt > :now)
              AND (a.route IS NULL OR a.route.id IN :routeIds)
            ORDER BY CASE WHEN a.priority = com.campusbus.common.enums.AnnouncementPriority.URGENT THEN 0 ELSE 1 END,
                     a.createdAt DESC
            """)
    List<Announcement> findActiveForRoutes(
            @Param("routeIds") Collection<Long> routeIds,
            @Param("now") Instant now
    );

    @Query("""
            SELECT a FROM Announcement a
            LEFT JOIN FETCH a.route
            JOIN FETCH a.createdBy
            WHERE (a.expiresAt IS NULL OR a.expiresAt > :now)
              AND a.route IS NULL
            ORDER BY CASE WHEN a.priority = com.campusbus.common.enums.AnnouncementPriority.URGENT THEN 0 ELSE 1 END,
                     a.createdAt DESC
            """)
    List<Announcement> findActiveGlobal(@Param("now") Instant now);
}