package com.campusbus.admin;

import com.campusbus.common.entity.Route;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AdminRouteRepository extends JpaRepository<Route, Long> {

    boolean existsByRouteCodeIgnoreCase(String routeCode);

    Optional<Route> findByRouteCodeIgnoreCase(String routeCode);

    List<Route> findAllByOrderByRouteCodeAsc();
}