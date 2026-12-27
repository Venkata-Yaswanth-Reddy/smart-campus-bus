package com.campusbus.boarding;

import com.campusbus.common.exception.ApiException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QrTokenServiceTest {

    private final QrTokenService service = new QrTokenService();
    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    void generatedTokenParsesAndValidates() {
        QrTokenService.GeneratedQr qr = service.generateToken(42L, SECRET);
        QrTokenService.ParsedQr parsed = service.parsePayload(qr.payload());
        assertEquals(42L, parsed.tripId());
        assertDoesNotThrow(() -> service.validateToken(parsed, SECRET));
    }

    @Test
    void expiredWindowIsRejected() {
        long oldWindow = (Instant.now().getEpochSecond() / 30L) - 5L;
        QrTokenService.ParsedQr expired = new QrTokenService.ParsedQr(42L, oldWindow, "deadbeef");
        ApiException ex = assertThrows(ApiException.class, () -> service.validateToken(expired, SECRET));
        assertEquals("QR_EXPIRED", ex.getErrorCode());
    }

    @Test
    void tamperedSignatureIsRejected() {
        QrTokenService.GeneratedQr qr = service.generateToken(42L, SECRET);
        QrTokenService.ParsedQr parsed = service.parsePayload(qr.payload());
        String badSig = (parsed.signatureHex().startsWith("0") ? "1" : "0") + parsed.signatureHex().substring(1);
        QrTokenService.ParsedQr tampered = new QrTokenService.ParsedQr(parsed.tripId(), parsed.window(), badSig);

        ApiException ex = assertThrows(ApiException.class, () -> service.validateToken(tampered, SECRET));
        assertEquals("INVALID_QR_SIGNATURE", ex.getErrorCode());
    }
}