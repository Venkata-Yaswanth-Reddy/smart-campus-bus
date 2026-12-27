package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.*;
import com.campusbus.common.AuthenticatedUser;
import com.campusbus.common.enums.BoardingMethod;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminUserService userService;
    private final AdminOperationsService operationsService;

    public AdminController(AdminUserService userService, AdminOperationsService operationsService) {
        this.userService = userService;
        this.operationsService = operationsService;
    }

    // --- Master Stops ---
    @GetMapping("/stops")
    public List<MasterStopResponse> listMasterStops(@RequestParam(required = false) Boolean active) {
        return operationsService.listMasterStops(active);
    }

    @PostMapping("/stops")
    @ResponseStatus(HttpStatus.CREATED)
    public MasterStopResponse createMasterStop(@Valid @RequestBody CreateMasterStopRequest request) {
        return operationsService.createMasterStop(request);
    }

    @PatchMapping("/stops/{id}")
    public MasterStopResponse updateMasterStop(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMasterStopRequest request
    ) {
        return operationsService.updateMasterStop(id, request);
    }
    @DeleteMapping("/stops/{id}")
    public MessageResponse deleteMasterStop(@PathVariable Long id) {
        return operationsService.deleteMasterStop(id);
    }

    // --- Students ---
    @GetMapping("/students")
    public List<UserSummaryResponse> listStudents(
            @RequestParam(required = false) Long stopId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String search
    ) {
        return userService.listStudents(stopId, active, search);
    }

    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummaryResponse createStudent(@Valid @RequestBody CreateStudentRequest request) {
        return userService.createStudent(request);
    }

    @PatchMapping("/students/{id}")
    public UserSummaryResponse updateStudent(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStudentRequest request
    ) {
        return userService.updateStudent(id, request);
    }

    @PostMapping(value = "/students/import-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CsvImportResponse importStudentsCsv(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String defaultPassword
    ) {
        return userService.importStudentsCsv(file, defaultPassword);
    }
    @DeleteMapping("/students/{id}")
    public MessageResponse deleteStudent(@PathVariable Long id) {
        return userService.deleteStudent(id);
    }

    // --- Drivers ---
    @GetMapping("/drivers")
    public List<UserSummaryResponse> listDrivers(@RequestParam(required = false) Boolean active) {
        return userService.listDrivers(active);
    }

    @PostMapping("/drivers")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummaryResponse createDriver(@Valid @RequestBody CreateDriverRequest request) {
        return userService.createDriver(request);
    }

    @PatchMapping("/drivers/{id}")
    public UserSummaryResponse updateDriver(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDriverRequest request
    ) {
        return userService.updateDriver(id, request);
    }
    @PostMapping(value = "/drivers/import-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CsvImportResponse importDriversCsv(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String defaultPassword
    ) {
        return userService.importDriversCsv(file, defaultPassword);
    }
    @DeleteMapping("/drivers/{id}")
    public MessageResponse deleteDriver(@PathVariable Long id) {
        return userService.deleteDriver(id);
    }

    // --- Buses ---
    @GetMapping("/buses")
    public List<BusResponse> listBuses() {
        return operationsService.listBuses();
    }

    @PostMapping("/buses")
    @ResponseStatus(HttpStatus.CREATED)
    public BusResponse createBus(@Valid @RequestBody CreateBusRequest request) {
        return operationsService.createBus(request);
    }

    @PatchMapping("/buses/{id}")
    public BusResponse updateBus(@PathVariable Long id, @Valid @RequestBody UpdateBusRequest request) {
        return operationsService.updateBus(id, request);
    }
    @DeleteMapping("/buses/{id}")
    public MessageResponse deleteBus(@PathVariable Long id) {
        return operationsService.deleteBus(id);
    }

    // --- Directional Routes & Route Stops ---
    @GetMapping("/routes")
    public List<RouteResponse> listRoutes() {
        return operationsService.listRoutes();
    }

    @PostMapping("/routes")
    @ResponseStatus(HttpStatus.CREATED)
    public RouteResponse createRoute(@Valid @RequestBody CreateRouteRequest request) {
        return operationsService.createRoute(request);
    }

    @PatchMapping("/routes/{id}")
    public RouteResponse updateRoute(@PathVariable Long id, @Valid @RequestBody UpdateRouteRequest request) {
        return operationsService.updateRoute(id, request);
    }

    @PostMapping("/routes/{routeId}/stops")
    @ResponseStatus(HttpStatus.CREATED)
    public StopResponse addStop(
            @PathVariable Long routeId,
            @Valid @RequestBody RouteStopInputRequest request
    ) {
        return operationsService.addStopToRoute(routeId, request);
    }

    @DeleteMapping("/routes/{routeId}/stops/{routeStopId}")
    public MessageResponse deleteStop(@PathVariable Long routeId, @PathVariable Long routeStopId) {
        return operationsService.deleteStopFromRoute(routeId, routeStopId);
    }
    
    @DeleteMapping("/routes/{id}")
    public MessageResponse deleteRoute(@PathVariable Long id) {
        return operationsService.deleteRoute(id);
    }

    // --- Trips, Cancel/Replace & Boarding Audit ---
    @GetMapping("/trips")
    public List<TripResponse> listTrips(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return operationsService.listTrips(date);
    }

    @PostMapping("/trips")
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse createTrip(@Valid @RequestBody CreateTripRequest request) {
        return operationsService.createTrip(request);
    }

    @PostMapping("/trips/{tripId}/cancel")
    public CancelTripResponse cancelTrip(
            @PathVariable Long tripId,
            @Valid @RequestBody(required = false) CancelTripRequest request
    ) {
        return operationsService.cancelTrip(tripId, request);
    }

    @PostMapping("/trips/{tripId}/replace")
    @ResponseStatus(HttpStatus.CREATED)
    public ReplaceTripResponse replaceTrip(
            @PathVariable Long tripId,
            @Valid @RequestBody ReplaceTripRequest request
    ) {
        return operationsService.replaceTrip(tripId, request);
    }

    @GetMapping("/trips/{tripId}/boardings")
    public TripBoardingsResponse listTripBoardings(
            @PathVariable Long tripId,
            @RequestParam(required = false) BoardingMethod method
    ) {
        return operationsService.listTripBoardings(tripId, method);
    }
    @DeleteMapping("/trips/{tripId}")
    public MessageResponse deleteTrip(@PathVariable Long tripId) {
        return operationsService.deleteTrip(tripId);
    }

    // --- Announcements ---
    @GetMapping("/announcements")
    public List<AnnouncementResponse> listAnnouncements() {
        return operationsService.listAnnouncements();
    }

    @PostMapping("/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementResponse createAnnouncement(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateAnnouncementRequest request
    ) {
        return operationsService.createAnnouncement(currentUser.userId(), request);
    }

    @DeleteMapping("/announcements/{id}")
    public MessageResponse deleteAnnouncement(@PathVariable Long id) {
        return operationsService.deleteAnnouncement(id);
    }
}