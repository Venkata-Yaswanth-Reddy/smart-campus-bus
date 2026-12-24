package com.campusbus.boarding;

import com.campusbus.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

@Service
public class QrTokenService {

    private static final long WINDOW_SECONDS = 30L;
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    public record GeneratedQr(String payload, long window, long expiresInSeconds) {}

    public record ParsedQr(Long tripId, long window, String signatureHex) {}

    public GeneratedQr generateToken(Long tripId, String qrSecret) {
        long nowSeconds = Instant.now().getEpochSecond();
        long window = nowSeconds / WINDOW_SECONDS;
        long expiresInSeconds = WINDOW_SECONDS - (nowSeconds % WINDOW_SECONDS);
        String signature = computeHmacHex(tripId, window, qrSecret);
        String payload = tripId + "|" + window + "|" + signature;
        return new GeneratedQr(payload, window, expiresInSeconds);
    }

    public ParsedQr parsePayload(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QR", "QR payload is empty.");
        }
        String[] parts = rawPayload.trim().split("\\|");
        if (parts.length != 3) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QR", "Malformed QR code format.");
        }
        try {
            Long tripId = Long.parseLong(parts[0]);
            long window = Long.parseLong(parts[1]);
            String signatureHex = parts[2].trim().toLowerCase();
            if (signatureHex.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QR", "Missing QR signature.");
            }
            return new ParsedQr(tripId, window, signatureHex);
        } catch (NumberFormatException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QR", "Invalid trip ID or window in QR code.");
        }
    }

    public void validateToken(ParsedQr parsed, String qrSecret) {
        long currentWindow = Instant.now().getEpochSecond() / WINDOW_SECONDS;
        if (parsed.window() != currentWindow && parsed.window() != currentWindow - 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QR_EXPIRED",
                    "QR code has expired. Scan the latest code on the driver screen.");
        }

        String expectedHex = computeHmacHex(parsed.tripId(), parsed.window(), qrSecret);
        boolean matches = MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                parsed.signatureHex().getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QR_SIGNATURE",
                    "QR code signature is invalid.");
        }
    }

    private static String computeHmacHex(Long tripId, long window, String qrSecret) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec keySpec = new SecretKeySpec(qrSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
            mac.init(keySpec);
            byte[] raw = mac.doFinal((tripId + "|" + window).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 for trip QR.", ex);
        }
    }
}