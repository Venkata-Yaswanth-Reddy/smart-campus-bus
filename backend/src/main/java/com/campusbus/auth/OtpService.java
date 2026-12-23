package com.campusbus.auth;

import com.campusbus.common.entity.OtpToken;
import com.campusbus.common.entity.User;
import com.campusbus.common.enums.OtpPurpose;
import com.campusbus.common.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int MAX_ATTEMPTS = 3;
    private static final long RESEND_COOLDOWN_SECONDS = 60;

    private final OtpTokenRepository otpTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.otp.dev-console-log:false}")
    private boolean devConsoleLog;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    public OtpService(
        OtpTokenRepository otpTokenRepository,
        PasswordEncoder passwordEncoder,
        ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this.otpTokenRepository = otpTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSenderProvider = mailSenderProvider;
    }

    @Transactional
    public void generateAndSendOtp(User user, OtpPurpose purpose) {
        Instant now = Instant.now();

        otpTokenRepository.findTopByUserIdAndPurposeOrderByCreatedAtDesc(user.getId(), purpose)
            .ifPresent(lastToken -> {
                long elapsed = Duration.between(lastToken.getCreatedAt(), now).getSeconds();
                if (elapsed < RESEND_COOLDOWN_SECONDS) {
                    long remaining = RESEND_COOLDOWN_SECONDS - elapsed;
                    throw ApiException.tooManyRequests(
                        "OTP_COOLDOWN",
                        "Please wait " + remaining + " seconds before requesting another OTP."
                    );
                }
            });

        otpTokenRepository.invalidateActiveTokens(user.getId(), purpose);

        String rawOtp = String.valueOf(100000 + secureRandom.nextInt(900000));

        OtpToken token = new OtpToken();
        token.setUser(user);
        token.setOtpHash(passwordEncoder.encode(rawOtp));
        token.setPurpose(purpose);
        token.setExpiresAt(now.plus(OTP_EXPIRY_MINUTES, ChronoUnit.MINUTES));
        token.setAttempts(0);
        token.setUsed(false);
        otpTokenRepository.save(token);

        deliverOtp(user, purpose, rawOtp);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void verifyAndConsumeOtp(User user, OtpPurpose purpose, String rawOtp) {
        OtpToken token = otpTokenRepository
            .findTopByUserIdAndPurposeAndUsedFalseOrderByCreatedAtDesc(user.getId(), purpose)
            .orElseThrow(() -> ApiException.badRequest("INVALID_OTP", "OTP is expired or incorrect."));

        if (Instant.now().isAfter(token.getExpiresAt())) {
            token.setUsed(true);
            otpTokenRepository.save(token);
            throw ApiException.badRequest("INVALID_OTP", "OTP is expired or incorrect.");
        }

        if (token.getAttempts() >= MAX_ATTEMPTS) {
            token.setUsed(true);
            otpTokenRepository.save(token);
            throw ApiException.tooManyRequests(
                "OTP_MAX_ATTEMPTS",
                "Maximum OTP attempts exceeded. Please request a new OTP."
            );
        }

        if (!passwordEncoder.matches(rawOtp.trim(), token.getOtpHash())) {
            int nextAttempts = token.getAttempts() + 1;
            token.setAttempts(nextAttempts);
            if (nextAttempts >= MAX_ATTEMPTS) {
                token.setUsed(true);
            }
            otpTokenRepository.save(token);
            throw ApiException.badRequest("INVALID_OTP", "OTP is expired or incorrect.");
        }

        token.setUsed(true);
        otpTokenRepository.save(token);
    }

    private void deliverOtp(User user, OtpPurpose purpose, String rawOtp) {
        if (devConsoleLog) {
            log.info("====================================================");
            log.info("[DEV OTP] loginId={} | email={} | purpose={} | OTP={}",
                user.getLoginId(), user.getEmail(), purpose, rawOtp);
            log.info("====================================================");
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender != null && mailFrom != null && !mailFrom.isBlank()) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(mailFrom);
                msg.setTo(user.getEmail());
                msg.setSubject("Smart Campus Bus — Verification OTP (" + purpose + ")");
                msg.setText(
                    "Hello " + user.getFullName() + ",\n\n"
                    + "Your one-time verification code is: " + rawOtp + "\n"
                    + "This code expires in " + OTP_EXPIRY_MINUTES + " minutes.\n\n"
                    + "If you did not request this, please ignore this email."
                );
                mailSender.send(msg);
            } catch (MailException ex) {
                if (!devConsoleLog) {
                    throw new ApiException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "EMAIL_DELIVERY_FAILED",
                        "Unable to send OTP email right now. Please try again."
                    );
                }
                log.warn("SMTP delivery failed in dev mode (OTP printed above): {}", ex.getMessage());
            }
        } else if (!devConsoleLog) {
            throw new ApiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "EMAIL_NOT_CONFIGURED",
                "Email delivery is not configured on the server."
            );
        }
    }
}
