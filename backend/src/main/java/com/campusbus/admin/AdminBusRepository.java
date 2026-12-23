package com.campusbus.admin;

import com.campusbus.common.entity.Bus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminBusRepository extends JpaRepository<Bus, Long> {

    boolean existsByBusNumberIgnoreCase(String busNumber);

    List<Bus> findAllByOrderByBusNumberAsc();
}