package com.campusbus.boarding;

import com.campusbus.common.entity.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BoardingRouteStopRepository extends JpaRepository<RouteStop, Long> {

    boolean existsByRouteIdAndStopId(Long routeId, Long stopId);

    Optional<RouteStop> findByRouteIdAndStopId(Long routeId, Long stopId);
}