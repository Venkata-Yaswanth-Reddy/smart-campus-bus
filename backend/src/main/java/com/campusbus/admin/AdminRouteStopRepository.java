package com.campusbus.admin;

import com.campusbus.common.entity.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AdminRouteStopRepository extends JpaRepository<RouteStop, Long> {

    boolean existsByRouteIdAndStopOrder(Long routeId, Integer stopOrder);

    Optional<RouteStop> findByRouteIdAndStopOrder(Long routeId, Integer stopOrder);

    List<RouteStop> findByRouteIdOrderByStopOrderAsc(Long routeId);

    @Query("""
            SELECT rs FROM RouteStop rs
            JOIN FETCH rs.route
            ORDER BY rs.route.id ASC, rs.stopOrder ASC
            """)
    List<RouteStop> findAllWithRouteOrdered();

    @Query("""
            SELECT rs FROM RouteStop rs
            WHERE rs.id = :stopId AND rs.route.id = :routeId
            """)
    Optional<RouteStop> findByIdAndRouteId(@Param("stopId") Long stopId, @Param("routeId") Long routeId);
}