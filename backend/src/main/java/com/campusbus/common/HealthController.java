package com.campusbus.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public Map<String, Object> health() {
        Integer routeCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM routes", Integer.class);
        Integer userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        return Map.of(
            "status", "UP",
            "database", "CONNECTED",
            "routesSeeded", routeCount != null ? routeCount : 0,
            "usersSeeded", userCount != null ? userCount : 0
        );
    }
}