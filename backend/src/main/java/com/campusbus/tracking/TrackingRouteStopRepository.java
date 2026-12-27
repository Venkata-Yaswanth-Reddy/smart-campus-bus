package com.campusbus.tracking;

import com.campusbus.common.entity.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TrackingRouteStopRepository extends JpaRepository<RouteStop, Long> {

    @Query("""
            SELECT rs FROM RouteStop rs
            JOIN FETCH rs.stop
            WHERE rs.route.id = :routeId
            ORDER BY rs.stopOrder ASC
            """)
    List<RouteStop> findByRouteIdWithStopOrderByStopOrderAsc(@Param("routeId") Long routeId);

    @Query("""
            SELECT rs FROM RouteStop rs
            JOIN FETCH rs.route
            JOIN FETCH rs.stop
            WHERE rs.route.id IN :routeIds
            ORDER BY rs.route.id ASC, rs.stopOrder ASC
            """)
    List<RouteStop> findByRouteIdInWithStopOrdered(@Param("routeIds") Collection<Long> routeIds);

    @Query("""
            SELECT rs FROM RouteStop rs
            JOIN FETCH rs.route
            JOIN FETCH rs.stop
            WHERE rs.stop.id = :masterStopId AND rs.route.active = true
            ORDER BY rs.route.routeCode ASC
            """)
    List<RouteStop> findByMasterStopIdWithActiveRoute(@Param("masterStopId") Long masterStopId);

    @Query("""
            SELECT rs FROM RouteStop rs
            JOIN FETCH rs.stop
            WHERE rs.id = :routeStopId AND rs.route.id = :routeId
            """)
    Optional<RouteStop> findByIdAndRouteIdWithStop(
            @Param("routeStopId") Long routeStopId,
            @Param("routeId") Long routeId
    );

    @Query("""
            SELECT rs.route.id, COUNT(rs.id)
            FROM RouteStop rs
            WHERE rs.route.id IN :routeIds
            GROUP BY rs.route.id
            """)
    List<Object[]> countByRouteIds(@Param("routeIds") Collection<Long> routeIds);
}