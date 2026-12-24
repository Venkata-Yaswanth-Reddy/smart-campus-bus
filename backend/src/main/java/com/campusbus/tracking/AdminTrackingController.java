package com.campusbus.tracking;

import com.campusbus.tracking.TrackingDtos.AdminLiveTripSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/tracking")
public class AdminTrackingController {

    private final TrackingService trackingService;

    public AdminTrackingController(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    @GetMapping("/live")
    public List<AdminLiveTripSummary> getLiveTrips() {
        return trackingService.getAdminLiveTrips();
    }
}