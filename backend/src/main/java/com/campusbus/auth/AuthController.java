package com.campusbus.auth;

import com.campusbus.auth.AuthDtos.*;
import com.campusbus.common.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login/initiate")
    public ResponseEntity<MessageResponse> initiateLogin(@Valid @RequestBody LoginInitiateRequest request) {
        return ResponseEntity.ok(authService.initiateLogin(request));
    }

    @PostMapping("/login/verify-otp")
    public ResponseEntity<AuthTokenResponse> verifyLoginOtp(@Valid @RequestBody LoginVerifyOtpRequest request) {
        return ResponseEntity.ok(authService.verifyLoginOtp(request));
    }

    @PostMapping("/password/forgot")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(authService.forgotPassword(request));
    }

    @PostMapping("/password/reset")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }

    @PostMapping("/password/change-request")
    public ResponseEntity<MessageResponse> requestPasswordChange(
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(authService.requestPasswordChange(currentUser));
    }

    @PostMapping("/password/change-confirm")
    public ResponseEntity<MessageResponse> confirmPasswordChange(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody ChangePasswordConfirmRequest request
    ) {
        return ResponseEntity.ok(authService.confirmPasswordChange(currentUser, request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(authService.getCurrentUserProfile(currentUser));
    }
}
