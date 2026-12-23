package com.campusbus.common.entity;

import com.campusbus.common.enums.BoardingMethod;
import jakarta.persistence.*;

import java.time.Instant;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "method", length = 20, nullable = false)
    private BoardingMethod method;

    @Column(name = "override_reason", length = 120)
    private String overrideReason;

    @Column(name = "boarded_at", nullable = false)
    private Instant boardedAt;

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

    public BoardingMethod getMethod() { return method; }
    public void setMethod(BoardingMethod method) { this.method = method; }

    public String getOverrideReason() { return overrideReason; }
    public void setOverrideReason(String overrideReason) { this.overrideReason = overrideReason; }

    public Instant getBoardedAt() { return boardedAt; }
    public void setBoardedAt(Instant boardedAt) { this.boardedAt = boardedAt; }
}