package com.campusbus.common.entity;

import com.campusbus.common.enums.BoardingMethod;
import com.campusbus.common.enums.TripDirection;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "boarding_logs",
    uniqueConstraints = @UniqueConstraint(columnNames = {"trip_id", "student_id"})
)
public class BoardingLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(name = "trip_date", nullable = false)
    private LocalDate tripDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", length = 20, nullable = false)
    private TripDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", length = 20, nullable = false)
    private BoardingMethod method;

    @Column(name = "override_reason", length = 120)
    private String overrideReason;

    @Column(name = "boarded_at", nullable = false)
    private Instant boardedAt;

    @Column(name = "voided", nullable = false)
    private boolean voided = false;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Column(name = "void_reason", length = 160)
    private String voidReason;

    public BoardingLog() {}

    @PrePersist
    protected void onCreate() {
        if (this.boardedAt == null) {
            this.boardedAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Trip getTrip() { return trip; }
    public void setTrip(Trip trip) { this.trip = trip; }

    public User getStudent() { return student; }
    public void setStudent(User student) { this.student = student; }

    public LocalDate getTripDate() { return tripDate; }
    public void setTripDate(LocalDate tripDate) { this.tripDate = tripDate; }

    public TripDirection getDirection() { return direction; }
    public void setDirection(TripDirection direction) { this.direction = direction; }

    public BoardingMethod getMethod() { return method; }
    public void setMethod(BoardingMethod method) { this.method = method; }

    public String getOverrideReason() { return overrideReason; }
    public void setOverrideReason(String overrideReason) { this.overrideReason = overrideReason; }

    public Instant getBoardedAt() { return boardedAt; }
    public void setBoardedAt(Instant boardedAt) { this.boardedAt = boardedAt; }

    public boolean isVoided() { return voided; }
    public void setVoided(boolean voided) { this.voided = voided; }

    public Instant getVoidedAt() { return voidedAt; }
    public void setVoidedAt(Instant voidedAt) { this.voidedAt = voidedAt; }

    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
}