package com.campusbus.tracking;

import com.campusbus.common.entity.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TrackingRouteStopRepository extends JpaRepository<RouteStop, Long> {

    List<RouteStop> findByRouteIdOrderByStopOrderAsc(Long routeId);

    Optional<RouteStop> findByIdAndRouteId(Long stopId, Long routeId);

    long countByRouteId(Long routeId);
}