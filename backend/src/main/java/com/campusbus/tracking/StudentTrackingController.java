package com.campusbus.tracking;

import com.campusbus.common.AuthenticatedUser;
import com.campusbus.tracking.TrackingDtos.StudentLiveTrackingResponse;
import com.campusbus.tracking.TrackingDtos.StudentRouteSearchResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/tracking")
public class StudentTrackingController {

    private final TrackingService trackingService;

    public StudentTrackingController(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    @GetMapping("/live")
    public StudentLiveTrackingResponse getLiveTracking(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return trackingService.getStudentLiveTracking(currentUser.userId());
    }

    @GetMapping("/search")
    public StudentRouteSearchResponse searchRoutes(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String q
    ) {
        return trackingService.searchRoutesForStudent(currentUser.userId(), q);
    }
}