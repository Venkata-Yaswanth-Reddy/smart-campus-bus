package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.*;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.UserRole;
import com.campusbus.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class AdminUserService {

    private static final String DEFAULT_IMPORT_PASSWORD = "Pass@123";

    private final AdminUserRepository userRepository;
    private final AdminRouteRepository routeRepository;
    private final AdminRouteStopRepository stopRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(
            AdminUserRepository userRepository,
            AdminRouteRepository routeRepository,
            AdminRouteStopRepository stopRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.routeRepository = routeRepository;
        this.stopRepository = stopRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listStudents(Long routeId, Boolean active, String search) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return userRepository.findAllByRoleWithRouteAndStop(UserRole.STUDENT).stream()
                .filter(u -> routeId == null || (u.getAssignedRoute() != null && u.getAssignedRoute().getId().equals(routeId)))
                .filter(u -> active == null || u.isActive() == active)
                .filter(u -> term.isEmpty()
                        || u.getLoginId().toLowerCase(Locale.ROOT).contains(term)
                        || u.getFullName().toLowerCase(Locale.ROOT).contains(term)
                        || u.getEmail().toLowerCase(Locale.ROOT).contains(term))
                .map(AdminUserService::toUserSummary)
                .toList();
    }

    @Transactional
    public UserSummaryResponse createStudent(CreateStudentRequest req) {
        String loginId = req.loginId().trim();
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        ensureUniqueLoginAndEmail(loginId, email);

        Route route = resolveRoute(req.routeId());
        RouteStop stop = resolveStop(route, req.stopId());

        String rawPassword = (req.password() == null || req.password().isBlank())
                ? DEFAULT_IMPORT_PASSWORD
                : req.password();
        if (rawPassword.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "Password must be at least 8 characters.");
        }

        User user = new User();
        user.setLoginId(loginId);
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(UserRole.STUDENT);
        user.setAssignedRoute(route);
        user.setAssignedStop(stop);
        user.setActive(true);

        User saved = userRepository.save(user);
        return toUserSummary(saved);
    }

    @Transactional
    public UserSummaryResponse updateStudent(Long id, UpdateStudentRequest req) {
        User user = userRepository.findByIdWithRouteAndStop(id)
                .filter(u -> u.getRole() == UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Student not found."));

        if (req.fullName() != null && !req.fullName().isBlank()) {
            user.setFullName(req.fullName().trim());
        }
        if (req.email() != null && !req.email().isBlank()) {
            String email = req.email().trim().toLowerCase(Locale.ROOT);
            if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
                throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email is already registered.");
            }
            user.setEmail(email);
        }
        if (req.routeId() != null) {
            Route route = resolveRoute(req.routeId());
            user.setAssignedRoute(route);
            if (req.stopId() != null) {
                user.setAssignedStop(resolveStop(route, req.stopId()));
            } else if (user.getAssignedStop() != null
                    && !user.getAssignedStop().getRoute().getId().equals(route.getId())) {
                user.setAssignedStop(null);
            }
        } else if (req.stopId() != null) {
            if (user.getAssignedRoute() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ROUTE_REQUIRED", "Assign a route before assigning a stop.");
            }
            user.setAssignedStop(resolveStop(user.getAssignedRoute(), req.stopId()));
        }
        if (req.active() != null) {
            user.setActive(req.active());
        }

        User saved = userRepository.save(user);
        return toUserSummary(saved);
    }

    @Transactional
    public CsvImportResponse importStudentsCsv(MultipartFile file, String defaultPasswordParam) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_CSV", "Please upload a non-empty CSV file.");
        }

        String defaultPassword = (defaultPasswordParam == null || defaultPasswordParam.isBlank())
                ? DEFAULT_IMPORT_PASSWORD
                : defaultPasswordParam;
        if (defaultPassword.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "Default password must be at least 8 characters.");
        }

        String encodedDefaultPassword = passwordEncoder.encode(defaultPassword);
        List<CsvImportError> errors = new ArrayList<>();
        int totalRows = 0;
        int importedCount = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                String cleaned = line.replace("\uFEFF", "").trim();
                if (cleaned.isEmpty()) {
                    continue;
                }

                List<String> cols = parseCsvLine(cleaned);
                if (lineNum == 1 && !cols.isEmpty() && cols.get(0).equalsIgnoreCase("login_id")) {
                    continue; // header row
                }

                totalRows++;
                if (cols.size() < 5) {
                    errors.add(new CsvImportError(lineNum, cols.isEmpty() ? "" : cols.get(0),
                            "Expected 5 columns: login_id,full_name,email,route_code,stop_order"));
                    continue;
                }

                String loginId = cols.get(0).trim();
                String fullName = cols.get(1).trim();
                String email = cols.get(2).trim().toLowerCase(Locale.ROOT);
                String routeCode = cols.get(3).trim();
                String stopOrderStr = cols.get(4).trim();

                if (loginId.isEmpty() || fullName.isEmpty() || email.isEmpty() || !email.contains("@")) {
                    errors.add(new CsvImportError(lineNum, loginId, "Missing or invalid login_id, full_name, or email."));
                    continue;
                }

                if (userRepository.existsByLoginIdIgnoreCase(loginId)) {
                    errors.add(new CsvImportError(lineNum, loginId, "login_id already exists."));
                    continue;
                }
                if (userRepository.existsByEmailIgnoreCase(email)) {
                    errors.add(new CsvImportError(lineNum, loginId, "email already exists."));
                    continue;
                }

                Route route = null;
                RouteStop stop = null;
                if (!routeCode.isEmpty()) {
                    route = routeRepository.findByRouteCodeIgnoreCase(routeCode).orElse(null);
                    if (route == null) {
                        errors.add(new CsvImportError(lineNum, loginId, "Unknown route_code: " + routeCode));
                        continue;
                    }
                    if (!stopOrderStr.isEmpty()) {
                        int stopOrder;
                        try {
                            stopOrder = Integer.parseInt(stopOrderStr);
                        } catch (NumberFormatException ex) {
                            errors.add(new CsvImportError(lineNum, loginId, "Invalid stop_order: " + stopOrderStr));
                            continue;
                        }
                        stop = stopRepository.findByRouteIdAndStopOrder(route.getId(), stopOrder).orElse(null);
                        if (stop == null) {
                            errors.add(new CsvImportError(lineNum, loginId,
                                    "Stop order " + stopOrder + " not found on route " + routeCode));
                            continue;
                        }
                    }
                }

                User student = new User();
                student.setLoginId(loginId);
                student.setFullName(fullName);
                student.setEmail(email);
                student.setPasswordHash(encodedDefaultPassword);
                student.setRole(UserRole.STUDENT);
                student.setAssignedRoute(route);
                student.setAssignedStop(stop);
                student.setActive(true);
                userRepository.save(student);
                importedCount++;
            }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV_READ_ERROR", "Unable to read uploaded CSV file.");
        }

        return new CsvImportResponse(totalRows, importedCount, totalRows - importedCount, defaultPassword, errors);
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listDrivers(Boolean active) {
        return userRepository.findAllByRoleWithRouteAndStop(UserRole.DRIVER).stream()
                .filter(u -> active == null || u.isActive() == active)
                .map(AdminUserService::toUserSummary)
                .toList();
    }

    @Transactional
    public UserSummaryResponse createDriver(CreateDriverRequest req) {
        String loginId = req.loginId().trim();
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        ensureUniqueLoginAndEmail(loginId, email);

        String rawPassword = (req.password() == null || req.password().isBlank())
                ? DEFAULT_IMPORT_PASSWORD
                : req.password();
        if (rawPassword.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "Password must be at least 8 characters.");
        }

        User driver = new User();
        driver.setLoginId(loginId);
        driver.setFullName(req.fullName().trim());
        driver.setEmail(email);
        driver.setPasswordHash(passwordEncoder.encode(rawPassword));
        driver.setRole(UserRole.DRIVER);
        driver.setActive(true);

        return toUserSummary(userRepository.save(driver));
    }

    @Transactional
    public UserSummaryResponse updateDriver(Long id, UpdateDriverRequest req) {
        User driver = userRepository.findByIdWithRouteAndStop(id)
                .filter(u -> u.getRole() == UserRole.DRIVER)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DRIVER_NOT_FOUND", "Driver not found."));

        if (req.fullName() != null && !req.fullName().isBlank()) {
            driver.setFullName(req.fullName().trim());
        }
        if (req.email() != null && !req.email().isBlank()) {
            String email = req.email().trim().toLowerCase(Locale.ROOT);
            if (!email.equalsIgnoreCase(driver.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
                throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email is already registered.");
            }
            driver.setEmail(email);
        }
        if (req.active() != null) {
            driver.setActive(req.active());
        }

        return toUserSummary(userRepository.save(driver));
    }

    private void ensureUniqueLoginAndEmail(String loginId, String email) {
        if (userRepository.existsByLoginIdIgnoreCase(loginId)) {
            throw new ApiException(HttpStatus.CONFLICT, "LOGIN_ID_EXISTS", "Login ID already exists: " + loginId);
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email already exists: " + email);
        }
    }

    private Route resolveRoute(Long routeId) {
        if (routeId == null) {
            return null;
        }
        return routeRepository.findById(routeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Route not found."));
    }

    private RouteStop resolveStop(Route route, Long stopId) {
        if (stopId == null) {
            return null;
        }
        if (route == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROUTE_REQUIRED", "Route must be selected when assigning a stop.");
        }
        return stopRepository.findByIdAndRouteId(stopId, route.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STOP",
                        "Selected stop does not belong to the assigned route."));
    }

    private static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    static UserSummaryResponse toUserSummary(User u) {
        Route r = u.getAssignedRoute();
        RouteStop s = u.getAssignedStop();
        return new UserSummaryResponse(
                u.getId(),
                u.getLoginId(),
                u.getFullName(),
                u.getEmail(),
                u.getRole(),
                u.isActive(),
                r != null ? r.getId() : null,
                r != null ? r.getRouteCode() : null,
                r != null ? r.getRouteName() : null,
                s != null ? s.getId() : null,
                s != null ? s.getStopName() : null,
                s != null ? s.getStopOrder() : null,
                u.getCreatedAt()
        );
    }
}