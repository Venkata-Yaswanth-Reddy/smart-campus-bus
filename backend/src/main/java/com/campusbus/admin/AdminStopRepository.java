package com.campusbus.admin;

import com.campusbus.common.entity.Stop;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AdminStopRepository extends JpaRepository<Stop, Long> {

    boolean existsByStopNameIgnoreCase(String stopName);

    Optional<Stop> findByStopNameIgnoreCase(String stopName);

    List<Stop> findAllByOrderByStopNameAsc();

    List<Stop> findByActiveTrueOrderByStopNameAsc();
}