package com.campusbus.common.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "route_stops",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = {"route_id", "stop_order"}),
        @UniqueConstraint(columnNames = {"route_id", "stop_id"})
    }
)
public class RouteStop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_id", nullable = false)
    private Route route;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stop_id", nullable = false)
    private Stop stop;

    @Column(name = "stop_order", nullable = false)
    private Integer stopOrder;

    @Column(name = "geofence_radius_m", nullable = false)
    private Integer geofenceRadiusM = 150;

    @Column(name = "scheduled_offset_min", nullable = false)
    private Integer scheduledOffsetMin;

    public RouteStop() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Route getRoute() { return route; }
    public void setRoute(Route route) { this.route = route; }

    public Stop getStop() { return stop; }
    public void setStop(Stop stop) { this.stop = stop; }

    public Integer getStopOrder() { return stopOrder; }
    public void setStopOrder(Integer stopOrder) { this.stopOrder = stopOrder; }

    public Integer getGeofenceRadiusM() { return geofenceRadiusM; }
    public void setGeofenceRadiusM(Integer geofenceRadiusM) { this.geofenceRadiusM = geofenceRadiusM; }

    public Integer getScheduledOffsetMin() { return scheduledOffsetMin; }
    public void setScheduledOffsetMin(Integer scheduledOffsetMin) { this.scheduledOffsetMin = scheduledOffsetMin; }
}