package com.campusbus.common.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "route_stops",
    uniqueConstraints = @UniqueConstraint(columnNames = {"route_id", "stop_order"})
)
public class RouteStop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_id", nullable = false)
    private Route route;

    @Column(name = "stop_name", length = 120, nullable = false)
    private String stopName;

    @Column(name = "stop_order", nullable = false)
    private Integer stopOrder;

    @Column(name = "latitude", nullable = false)
    private Double latitude;

    @Column(name = "longitude", nullable = false)
    private Double longitude;

    @Column(name = "geofence_radius_m", nullable = false)
    private Integer geofenceRadiusM = 150;

    @Column(name = "scheduled_offset_min", nullable = false)
    private Integer scheduledOffsetMin;

    public RouteStop() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Route getRoute() { return route; }
    public void setRoute(Route route) { this.route = route; }

    public String getStopName() { return stopName; }
    public void setStopName(String stopName) { this.stopName = stopName; }

    public Integer getStopOrder() { return stopOrder; }
    public void setStopOrder(Integer stopOrder) { this.stopOrder = stopOrder; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Integer getGeofenceRadiusM() { return geofenceRadiusM; }
    public void setGeofenceRadiusM(Integer geofenceRadiusM) { this.geofenceRadiusM = geofenceRadiusM; }

    public Integer getScheduledOffsetMin() { return scheduledOffsetMin; }
    public void setScheduledOffsetMin(Integer scheduledOffsetMin) { this.scheduledOffsetMin = scheduledOffsetMin; }
}