package com.campusbus.auth;

import com.campusbus.auth.AuthDtos.*;
import com.campusbus.common.AuthenticatedUser;
import com.campusbus.common.entity.Route;
import com.campusbus.common.entity.RouteStop;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.OtpPurpose;
import com.campusbus.common.exception.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final JwtService jwtService;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        OtpService otpService,
        JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
        this.jwtService = jwtService;
    }

    @Transactional
    public MessageResponse initiateLogin(LoginInitiateRequest req) {
        User user = userRepository.findWithAssignmentsByLoginId(req.loginId().trim())
            .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid login ID or password."));

        if (!user.isActive()) {
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Your account is inactive. Contact transport admin.");
        }

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid login ID or password.");
        }

        otpService.generateAndSendOtp(user, OtpPurpose.LOGIN);
        return new MessageResponse("OTP sent to " + maskEmail(user.getEmail()) + ".");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthTokenResponse verifyLoginOtp(LoginVerifyOtpRequest req) {
        User user = userRepository.findWithAssignmentsByLoginId(req.loginId().trim())
            .orElseThrow(() -> ApiException.badRequest("INVALID_OTP", "OTP is expired or incorrect."));

        if (!user.isActive()) {
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Your account is inactive. Contact transport admin.");
        }

        otpService.verifyAndConsumeOtp(user, OtpPurpose.LOGIN, req.otp());
        String token = jwtService.generateToken(user);
        return new AuthTokenResponse(token, toProfile(user));
    }

    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest req) {
        User user = userRepository.findWithAssignmentsByLoginId(req.loginId().trim())
            .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "No account found with that login ID."));

        if (!user.isActive()) {
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Your account is inactive. Contact transport admin.");
        }

        otpService.generateAndSendOtp(user, OtpPurpose.FORGOT_PASSWORD);
        return new MessageResponse("Password reset OTP sent to " + maskEmail(user.getEmail()) + ".");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public MessageResponse resetPassword(ResetPasswordRequest req) {
        User user = userRepository.findWithAssignmentsByLoginId(req.loginId().trim())
            .orElseThrow(() -> ApiException.badRequest("INVALID_OTP", "OTP is expired or incorrect."));

        if (!user.isActive()) {
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Your account is inactive. Contact transport admin.");
        }

        otpService.verifyAndConsumeOtp(user, OtpPurpose.FORGOT_PASSWORD, req.otp());
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);

        return new MessageResponse("Password reset successful. You can now log in.");
    }

    @Transactional
    public MessageResponse requestPasswordChange(AuthenticatedUser currentUser) {
        User user = findActiveUserById(currentUser.userId());
        otpService.generateAndSendOtp(user, OtpPurpose.CHANGE_PASSWORD);
        return new MessageResponse("Verification OTP sent to " + maskEmail(user.getEmail()) + ".");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public MessageResponse confirmPasswordChange(AuthenticatedUser currentUser, ChangePasswordConfirmRequest req) {
        User user = findActiveUserById(currentUser.userId());
        otpService.verifyAndConsumeOtp(user, OtpPurpose.CHANGE_PASSWORD, req.otp());
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
        return new MessageResponse("Password updated successfully.");
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUserProfile(AuthenticatedUser currentUser) {
        User user = findActiveUserById(currentUser.userId());
        return toProfile(user);
    }

    private User findActiveUserById(Long userId) {
        User user = userRepository.findWithAssignmentsById(userId)
            .orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "User account no longer exists."));
        if (!user.isActive()) {
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Your account is inactive. Contact transport admin.");
        }
        return user;
    }

    private UserProfileResponse toProfile(User user) {
        Route r = user.getAssignedRoute();
        RouteStop s = user.getAssignedStop();

        RouteSummary routeSummary = (r == null) ? null
            : new RouteSummary(r.getId(), r.getRouteCode(), r.getRouteName());
        StopSummary stopSummary = (s == null) ? null
            : new StopSummary(s.getId(), s.getStopName(), s.getStopOrder(), s.getScheduledOffsetMin());

        return new UserProfileResponse(
            user.getId(),
            user.getLoginId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole(),
            user.isActive(),
            routeSummary,
            stopSummary
        );
    }

    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return email;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
