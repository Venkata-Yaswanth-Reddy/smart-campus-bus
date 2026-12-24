package com.campusbus.tracking;

import com.campusbus.common.enums.SignalStatus;
import com.campusbus.common.enums.TripStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class SignalLossScheduler {

    private static final Logger log = LoggerFactory.getLogger(SignalLossScheduler.class);

    private final TrackingTripRepository tripRepository;
    private final long signalLostSeconds;

    public SignalLossScheduler(
            TrackingTripRepository tripRepository,
            @Value("${app.tracking.signal-lost-seconds:90}") long signalLostSeconds
    ) {
        this.tripRepository = tripRepository;
        this.signalLostSeconds = signalLostSeconds;
    }

    @Scheduled(
            initialDelayString = "${app.tracking.signal-initial-delay-ms:30000}",
            fixedDelayString = "${app.tracking.signal-check-ms:30000}"
    )
    @Transactional
    public void flagStaleSignals() {
        Instant cutoff = Instant.now().minusSeconds(signalLostSeconds);
        int updated = tripRepository.markStaleTripsSignalLost(
                TripStatus.IN_TRANSIT,
                SignalStatus.OK,
                SignalStatus.SIGNAL_LOST,
                cutoff
        );
        if (updated > 0) {
            log.warn("Marked {} in-transit trip(s) as SIGNAL_LOST (no GPS ping in >{}s).",
                    updated, signalLostSeconds);
        }
    }
}