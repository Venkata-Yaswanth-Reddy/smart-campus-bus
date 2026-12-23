package com.campusbus.common.entity;

import com.campusbus.common.enums.StopLogSource;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "trip_stop_logs",
    uniqueConstraints = @UniqueConstraint(columnNames = {"trip_id", "stop_id"})
)
public class TripStopLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stop_id", nullable = false)
    private RouteStop stop;

    @Column(name = "stop_order", nullable = false)
    private Integer stopOrder;

    @Column(name = "reached_at", nullable = false)
    private Instant reachedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 20, nullable = false)
    private StopLogSource source;

    public TripStopLog() {}

    @PrePersist
    protected void onCreate() {
        if (this.reachedAt == null) {
            this.reachedAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Trip getTrip() { return trip; }
    public void setTrip(Trip trip) { this.trip = trip; }

    public RouteStop getStop() { return stop; }
    public void setStop(RouteStop stop) { this.stop = stop; }

    public Integer getStopOrder() { return stopOrder; }
    public void setStopOrder(Integer stopOrder) { this.stopOrder = stopOrder; }

    public Instant getReachedAt() { return reachedAt; }
    public void setReachedAt(Instant reachedAt) { this.reachedAt = reachedAt; }

    public StopLogSource getSource() { return source; }
    public void setSource(StopLogSource source) { this.source = source; }
}