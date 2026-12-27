package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.*;
import com.campusbus.common.entity.Stop;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.UserRole;
import com.campusbus.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.dao.DataIntegrityViolationException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

@Service
public class AdminUserService {

    private static final String DEFAULT_IMPORT_PASSWORD = "Pass@123";

    private final AdminUserRepository userRepository;
    private final AdminStopRepository masterStopRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(
            AdminUserRepository userRepository,
            AdminStopRepository masterStopRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.masterStopRepository = masterStopRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listStudents(Long stopId, Boolean active, String search) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return userRepository.findAllByRoleWithRouteAndStop(UserRole.STUDENT).stream()
                .filter(u -> stopId == null
                        || (u.getAssignedStop() != null && u.getAssignedStop().getId().equals(stopId)))
                .filter(u -> active == null || u.isActive() == active)
                .filter(u -> term.isEmpty()
                        || u.getLoginId().toLowerCase(Locale.ROOT).contains(term)
                        || u.getFullName().toLowerCase(Locale.ROOT).contains(term)
                        || u.getEmail().toLowerCase(Locale.ROOT).contains(term)
                        || (u.getAssignedStop() != null
                                && u.getAssignedStop().getStopName().toLowerCase(Locale.ROOT).contains(term)))
                .map(AdminUserService::toUserSummary)
                .toList();
    }

    @Transactional
    public UserSummaryResponse createStudent(CreateStudentRequest req) {
        String loginId = req.loginId().trim();
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        ensureUniqueLoginAndEmail(loginId, email);

        Stop stop = resolveStop(req.stopId());

        String rawPassword = (req.password() == null || req.password().isBlank())
                ? DEFAULT_IMPORT_PASSWORD
                : req.password();
        if (rawPassword.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                    "Password must be at least 8 characters.");
        }

        User user = new User();
        user.setLoginId(loginId);
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(UserRole.STUDENT);
        user.setAssignedRoute(null);
        user.setAssignedStop(stop);
        user.setActive(true);

        return toUserSummary(userRepository.save(user));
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
        if (Boolean.TRUE.equals(req.clearStop())) {
            user.setAssignedStop(null);
            user.setAssignedRoute(null);
        } else if (req.stopId() != null) {
            user.setAssignedStop(resolveStop(req.stopId()));
            user.setAssignedRoute(null);
        }
        if (req.active() != null) {
            user.setActive(req.active());
        }

        return toUserSummary(userRepository.save(user));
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                    "Default password must be at least 8 characters.");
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
                    continue;
                }

                totalRows++;
                if (cols.size() < 4) {
                    errors.add(new CsvImportError(lineNum, cols.isEmpty() ? "" : cols.get(0),
                            "Expected 4 columns: login_id,full_name,email,stop_name"));
                    continue;
                }

                String loginId = cols.get(0).trim();
                String fullName = cols.get(1).trim();
                String email = cols.get(2).trim().toLowerCase(Locale.ROOT);
                String stopName = cols.get(3).trim();

                if (loginId.isEmpty() || fullName.isEmpty() || email.isEmpty() || !email.contains("@")) {
                    errors.add(new CsvImportError(lineNum, loginId,
                            "Missing or invalid login_id, full_name, or email."));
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

                Stop stop = null;
                if (!stopName.isEmpty()) {
                    stop = masterStopRepository.findByStopNameIgnoreCase(stopName).orElse(null);
                    if (stop == null) {
                        errors.add(new CsvImportError(lineNum, loginId, "Unknown master stop_name: " + stopName));
                        continue;
                    }
                    if (!stop.isActive()) {
                        errors.add(new CsvImportError(lineNum, loginId, "Master stop is inactive: " + stopName));
                        continue;
                    }
                }

                User student = new User();
                student.setLoginId(loginId);
                student.setFullName(fullName);
                student.setEmail(email);
                student.setPasswordHash(encodedDefaultPassword);
                student.setRole(UserRole.STUDENT);
                student.setAssignedRoute(null);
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
    @Transactional
    public MessageResponse deleteStudent(Long id) {
        User student = userRepository.findById(id)
                .filter(u -> u.getRole() == UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Student not found."));
        try {
            userRepository.delete(student);
            userRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "STUDENT_IN_USE",
                    "Cannot delete student with boarding history. Deactivate the account instead.");
        }
        return new MessageResponse("Student " + student.getLoginId() + " deleted.");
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                    "Password must be at least 8 characters.");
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

    private Stop resolveStop(Long stopId) {
        if (stopId == null) {
            return null;
        }
        Stop stop = masterStopRepository.findById(stopId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOP_NOT_FOUND",
                        "Master stop not found."));
        if (!stop.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "STOP_INACTIVE",
                    "Selected stop '" + stop.getStopName() + "' is inactive.");
        }
        return stop;
    }
    @Transactional
    public CsvImportResponse importDriversCsv(MultipartFile file, String defaultPasswordParam) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_CSV", "Please upload a non-empty CSV file.");
        }

        String defaultPassword = (defaultPasswordParam == null || defaultPasswordParam.isBlank())
                ? DEFAULT_IMPORT_PASSWORD
                : defaultPasswordParam;
        if (defaultPassword.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                    "Default password must be at least 8 characters.");
        }

        String encodedDefaultPassword = passwordEncoder.encode(defaultPassword);
        List<CsvImportError> errors = new ArrayList<>();
        Set<String> seenLoginIds = new HashSet<>();
        Set<String> seenEmails = new HashSet<>();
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
                if (lineNum == 1 && !cols.isEmpty()
                        && (cols.get(0).equalsIgnoreCase("login_id")
                                || cols.get(0).equalsIgnoreCase("driver_id"))) {
                    continue;
                }

                totalRows++;
                if (cols.size() < 3) {
                    errors.add(new CsvImportError(lineNum, cols.isEmpty() ? "" : cols.get(0),
                            "Expected 3 columns: login_id,full_name,email"));
                    continue;
                }

                String loginId = cols.get(0).trim();
                String fullName = cols.get(1).trim();
                String email = cols.get(2).trim().toLowerCase(Locale.ROOT);

                if (loginId.isEmpty() || fullName.isEmpty() || email.isEmpty() || !email.contains("@")) {
                    errors.add(new CsvImportError(lineNum, loginId,
                            "Missing or invalid login_id, full_name, or email."));
                    continue;
                }
                if (loginId.length() > 40 || fullName.length() > 120 || email.length() > 160) {
                    errors.add(new CsvImportError(lineNum, loginId,
                            "Field length exceeded (max: login_id 40, full_name 120, email 160)."));
                    continue;
                }

                String loginKey = loginId.toLowerCase(Locale.ROOT);
                if (!seenLoginIds.add(loginKey) || userRepository.existsByLoginIdIgnoreCase(loginId)) {
                    errors.add(new CsvImportError(lineNum, loginId, "login_id already exists."));
                    continue;
                }
                if (!seenEmails.add(email) || userRepository.existsByEmailIgnoreCase(email)) {
                    errors.add(new CsvImportError(lineNum, loginId, "email already exists."));
                    continue;
                }

                User driver = new User();
                driver.setLoginId(loginId);
                driver.setFullName(fullName);
                driver.setEmail(email);
                driver.setPasswordHash(encodedDefaultPassword);
                driver.setRole(UserRole.DRIVER);
                driver.setAssignedRoute(null);
                driver.setAssignedStop(null);
                driver.setActive(true);
                userRepository.save(driver);
                importedCount++;
            }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV_READ_ERROR", "Unable to read uploaded CSV file.");
        }

        return new CsvImportResponse(totalRows, importedCount, totalRows - importedCount, defaultPassword, errors);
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
        Stop s = u.getAssignedStop();
        return new UserSummaryResponse(
                u.getId(),
                u.getLoginId(),
                u.getFullName(),
                u.getEmail(),
                u.getRole(),
                u.isActive(),
                s != null ? s.getId() : null,
                s != null ? s.getStopName() : null,
                u.getCreatedAt()
        );
    }

    @Transactional
    public MessageResponse deleteDriver(Long id) {
        User driver = userRepository.findById(id)
                .filter(u -> u.getRole() == UserRole.DRIVER)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DRIVER_NOT_FOUND", "Driver not found."));
        try {
            userRepository.delete(driver);
            userRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "DRIVER_IN_USE",
                    "Cannot delete driver assigned to trips. Deactivate the account instead.");
        }
        return new MessageResponse("Driver " + driver.getLoginId() + " deleted.");
    }
}