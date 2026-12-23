package com.campusbus.admin;

import com.campusbus.admin.AdminDtos.StudentHomeResponse;
import com.campusbus.common.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student")
public class StudentHomeController {

    private final StudentHomeService studentHomeService;

    public StudentHomeController(StudentHomeService studentHomeService) {
        this.studentHomeService = studentHomeService;
    }

    @GetMapping("/home")
    public StudentHomeResponse getHome(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return studentHomeService.getStudentHome(currentUser.userId());
    }
}