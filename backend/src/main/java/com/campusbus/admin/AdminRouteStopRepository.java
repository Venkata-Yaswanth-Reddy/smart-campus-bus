package com.campusbus.admin;

import com.campusbus.common.entity.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AdminRouteStopRepository extends JpaRepository<RouteStop, Long> {

    boolean existsByRouteIdAndStopOrder(Long routeId, Integer stopOrder);

    boolean existsByRouteIdAndStopId(Long routeId, Long stopId);

    boolean existsByStopId(Long stopId);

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
            ORDER BY rs.route.id ASC, rs.stopOrder ASC
            """)
    List<RouteStop> findAllWithRouteAndStopOrdered();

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
            WHERE rs.stop.id = :stopId AND rs.route.active = true
            ORDER BY rs.route.routeCode ASC
            """)
    List<RouteStop> findByStopIdWithActiveRouteAndStop(@Param("stopId") Long stopId);

    @Query("""
            SELECT rs FROM RouteStop rs
            JOIN FETCH rs.stop
            WHERE rs.id = :routeStopId AND rs.route.id = :routeId
            """)
    Optional<RouteStop> findByIdAndRouteIdWithStop(
            @Param("routeStopId") Long routeStopId,
            @Param("routeId") Long routeId
    );
}