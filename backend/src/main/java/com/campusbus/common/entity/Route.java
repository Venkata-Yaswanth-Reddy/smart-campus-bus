package com.campusbus.common.entity;

import com.campusbus.common.enums.TripDirection;
import jakarta.persistence.*;

@Entity
@Table(name = "routes")
public class Route {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "route_code", length = 30, nullable = false, unique = true)
    private String routeCode;

    @Column(name = "route_name", length = 120, nullable = false)
    private String routeName;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", length = 20, nullable = false)
    private TripDirection direction = TripDirection.INBOUND;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public Route() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRouteCode() { return routeCode; }
    public void setRouteCode(String routeCode) { this.routeCode = routeCode; }

    public String getRouteName() { return routeName; }
    public void setRouteName(String routeName) { this.routeName = routeName; }

    public TripDirection getDirection() { return direction; }
    public void setDirection(TripDirection direction) { this.direction = direction; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}