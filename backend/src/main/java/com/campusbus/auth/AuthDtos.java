package com.campusbus.auth;

import com.campusbus.common.enums.TripDirection;
import com.campusbus.common.enums.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginInitiateRequest(
        @NotBlank(message = "loginId is required") String loginId,
        @NotBlank(message = "password is required") String password
    ) {}

    public record LoginVerifyOtpRequest(
        @NotBlank(message = "loginId is required") String loginId,
        @NotBlank(message = "otp is required")
        @Pattern(regexp = "\\d{6}", message = "OTP must be exactly 6 digits") String otp
    ) {}

    public record ForgotPasswordRequest(
        @NotBlank(message = "loginId is required") String loginId
    ) {}

    public record ResetPasswordRequest(
        @NotBlank(message = "loginId is required") String loginId,
        @NotBlank(message = "otp is required")
        @Pattern(regexp = "\\d{6}", message = "OTP must be exactly 6 digits") String otp,
        @NotBlank(message = "newPassword is required")
        @Size(min = 8, max = 100, message = "Password must be at least 8 characters") String newPassword
    ) {}

    public record ChangePasswordConfirmRequest(
        @NotBlank(message = "otp is required")
        @Pattern(regexp = "\\d{6}", message = "OTP must be exactly 6 digits") String otp,
        @NotBlank(message = "newPassword is required")
        @Size(min = 8, max = 100, message = "Password must be at least 8 characters") String newPassword
    ) {}

    public record MessageResponse(String message) {}

    public record RouteSummary(Long id, String routeCode, String routeName, TripDirection direction) {}

    public record StopSummary(Long id, String stopName, Double latitude, Double longitude) {}

    public record UserProfileResponse(
        Long id,
        String loginId,
        String fullName,
        String email,
        UserRole role,
        boolean active,
        RouteSummary assignedRoute,
        StopSummary assignedStop
    ) {}

    public record AuthTokenResponse(
        String token,
        UserProfileResponse user
    ) {}
}