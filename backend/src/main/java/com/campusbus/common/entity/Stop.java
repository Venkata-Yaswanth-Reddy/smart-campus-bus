package com.campusbus.common.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "stops")
public class Stop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stop_name", length = 120, nullable = false, unique = true)
    private String stopName;

    @Column(name = "latitude", nullable = false)
    private Double latitude;

    @Column(name = "longitude", nullable = false)
    private Double longitude;

    @Column(name = "default_geofence_radius_m", nullable = false)
    private Integer defaultGeofenceRadiusM = 150;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public Stop() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getStopName() { return stopName; }
    public void setStopName(String stopName) { this.stopName = stopName; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Integer getDefaultGeofenceRadiusM() { return defaultGeofenceRadiusM; }
    public void setDefaultGeofenceRadiusM(Integer defaultGeofenceRadiusM) {
        this.defaultGeofenceRadiusM = defaultGeofenceRadiusM;
    }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}