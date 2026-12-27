package com.campusbus.tracking;

import com.campusbus.common.entity.Route;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrackingRouteRepository extends JpaRepository<Route, Long> {

    List<Route> findByActiveTrueOrderByRouteCodeAsc();
}