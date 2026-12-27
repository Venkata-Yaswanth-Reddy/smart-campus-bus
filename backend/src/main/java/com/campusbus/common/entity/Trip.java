package com.campusbus.common.entity;

import com.campusbus.common.enums.IncidentFlag;
import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.TripStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "trips")
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_id", nullable = false)
    private Route route;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bus_id", nullable = false)
    private Bus bus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "driver_id", nullable = false)
    private User driver;

    @Column(name = "trip_date", nullable = false)
    private LocalDate tripDate;

    @Column(name = "scheduled_start_time", nullable = false)
    private LocalTime scheduledStartTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", length = 20, nullable = false)
    private TripDirection direction = TripDirection.INBOUND;

    @Column(name = "is_replacement", nullable = false)
    private boolean replacement = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaced_trip_id")
    private Trip replacedTrip;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private TripStatus status = TripStatus.SCHEDULED;

    @Enumerated(EnumType.STRING)
    @Column(name = "signal_status", length = 20, nullable = false)
    private SignalStatus signalStatus = SignalStatus.OK;

    @Enumerated(EnumType.STRING)
    @Column(name = "incident_flag", length = 20, nullable = false)
    private IncidentFlag incidentFlag = IncidentFlag.NONE;

    @Column(name = "incident_note", length = 255)
    private String incidentNote;

    @Column(name = "qr_secret", length = 128, nullable = false)
    private String qrSecret;

    @Column(name = "last_lat")
    private Double lastLat;

    @Column(name = "last_lng")
    private Double lastLng;

    @Column(name = "last_ping_at")
    private Instant lastPingAt;

    @Column(name = "last_reached_stop_order", nullable = false)
    private Integer lastReachedStopOrder = 0;

    @Column(name = "current_delay_min", nullable = false)
    private Integer currentDelayMin = 0;

    public Trip() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Route getRoute() { return route; }
    public void setRoute(Route route) { this.route = route; }

    public Bus getBus() { return bus; }
    public void setBus(Bus bus) { this.bus = bus; }

    public User getDriver() { return driver; }
    public void setDriver(User driver) { this.driver = driver; }

    public LocalDate getTripDate() { return tripDate; }
    public void setTripDate(LocalDate tripDate) { this.tripDate = tripDate; }

    public LocalTime getScheduledStartTime() { return scheduledStartTime; }
    public void setScheduledStartTime(LocalTime scheduledStartTime) { this.scheduledStartTime = scheduledStartTime; }

    public TripDirection getDirection() { return direction; }
    public void setDirection(TripDirection direction) { this.direction = direction; }

    public boolean isReplacement() { return replacement; }
    public void setReplacement(boolean replacement) { this.replacement = replacement; }

    public Trip getReplacedTrip() { return replacedTrip; }
    public void setReplacedTrip(Trip replacedTrip) { this.replacedTrip = replacedTrip; }

    public TripStatus getStatus() { return status; }
    public void setStatus(TripStatus status) { this.status = status; }

    public SignalStatus getSignalStatus() { return signalStatus; }
    public void setSignalStatus(SignalStatus signalStatus) { this.signalStatus = signalStatus; }

    public IncidentFlag getIncidentFlag() { return incidentFlag; }
    public void setIncidentFlag(IncidentFlag incidentFlag) { this.incidentFlag = incidentFlag; }

    public String getIncidentNote() { return incidentNote; }
    public void setIncidentNote(String incidentNote) { this.incidentNote = incidentNote; }

    public String getQrSecret() { return qrSecret; }
    public void setQrSecret(String qrSecret) { this.qrSecret = qrSecret; }

    public Double getLastLat() { return lastLat; }
    public void setLastLat(Double lastLat) { this.lastLat = lastLat; }

    public Double getLastLng() { return lastLng; }
    public void setLastLng(Double lastLng) { this.lastLng = lastLng; }

    public Instant getLastPingAt() { return lastPingAt; }
    public void setLastPingAt(Instant lastPingAt) { this.lastPingAt = lastPingAt; }

    public Integer getLastReachedStopOrder() { return lastReachedStopOrder; }
    public void setLastReachedStopOrder(Integer lastReachedStopOrder) { this.lastReachedStopOrder = lastReachedStopOrder; }

    public Integer getCurrentDelayMin() { return currentDelayMin; }
    public void setCurrentDelayMin(Integer currentDelayMin) { this.currentDelayMin = currentDelayMin; }
}