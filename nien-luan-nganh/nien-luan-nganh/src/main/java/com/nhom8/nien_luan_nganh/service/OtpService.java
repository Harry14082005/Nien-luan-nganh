package com.nhom8.nien_luan_nganh.service;

import com.nhom8.nien_luan_nganh.dto.response.SendOtpResponse;
import com.nhom8.nien_luan_nganh.enums.OtpPurpose;
import com.nhom8.nien_luan_nganh.exception.AppException;
import com.nhom8.nien_luan_nganh.exception.ErrorCode;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dịch vụ quản lý mã xác thực OTP 6 số (hết hạn sau 5 phút, tối đa 5 lần nhập sai):
 * - Nhánh Email: Gửi email thật qua Gmail SMTP (khi đã cấu hình MAIL_USERNAME / MAIL_PASSWORD).
 * - Nhánh SĐT: Chế độ Demo/Sandbox (ghi log + trả demoOtp để hiển thị popup SMS giả lập).
 */
@Service
@Slf4j
public class OtpService {

    private static final int OTP_EXPIRY_SECONDS = 300;
    private static final int MAX_WRONG_ATTEMPTS = 5;
    private static final int RESEND_COOLDOWN_SECONDS = 30;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    private record OtpEntry(
            String code,
            LocalDateTime expiresAt,
            LocalDateTime lastSentAt,
            int wrongAttempts
    ) {}

    private final Map<String, OtpEntry> otpStore = new ConcurrentHashMap<>();

    public SendOtpResponse sendOtp(OtpPurpose purpose, String target) {
        if (purpose == null || !StringUtils.hasText(target)) {
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        String normalizedTarget = target.trim();
        boolean isEmail = normalizedTarget.matches("^[A-Za-z0-9+_.-]+@(.+)$");
        String key = buildKey(purpose, normalizedTarget);

        OtpEntry existing = otpStore.get(key);
        if (existing != null && existing.lastSentAt().plusSeconds(RESEND_COOLDOWN_SECONDS).isAfter(LocalDateTime.now())) {
            throw new AppException(ErrorCode.TOO_MANY_REQUESTS);
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        LocalDateTime now = LocalDateTime.now();
        otpStore.put(key, new OtpEntry(code, now.plusSeconds(OTP_EXPIRY_SECONDS), now, 0));

        if (isEmail) {
            boolean smtpReady = mailSender != null
                    && StringUtils.hasText(mailUsername)
                    && StringUtils.hasText(mailPassword);
            if (smtpReady) {
                sendRealEmailOtp(normalizedTarget, purpose, code);
                return SendOtpResponse.builder()
                        .channel("EMAIL")
                        .maskedTarget(maskTarget(normalizedTarget, true))
                        .expiresInSeconds(OTP_EXPIRY_SECONDS)
                        .demoOtp(null)
                        .build();
            } else {
                log.warn("[EMAIL DEMO OTP] SMTP chưa cấu hình (MAIL_USERNAME/MAIL_PASSWORD). Email: {} | Purpose: {} | OTP: {}",
                        normalizedTarget, purpose, code);
                return SendOtpResponse.builder()
                        .channel("EMAIL_DEMO")
                        .maskedTarget(maskTarget(normalizedTarget, true))
                        .expiresInSeconds(OTP_EXPIRY_SECONDS)
                        .demoOtp(code)
                        .build();
            }
        }

        // Nhánh SĐT: Chế độ Sandbox/Demo (log + trả demoOtp để Frontend hiển thị SMS giả lập)
        log.info("[SMS DEMO OTP] SĐT: {} | Purpose: {} | Mã OTP: {}", normalizedTarget, purpose, code);
        return SendOtpResponse.builder()
                .channel("SMS_DEMO")
                .maskedTarget(maskTarget(normalizedTarget, false))
                .expiresInSeconds(OTP_EXPIRY_SECONDS)
                .demoOtp(code)
                .build();
    }

    public void verifyOtp(OtpPurpose purpose, String target, String inputCode) {
        if (!StringUtils.hasText(inputCode)) {
            throw new AppException(ErrorCode.OTP_REQUIRED);
        }
        if (purpose == null || !StringUtils.hasText(target)) {
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        String normalizedTarget = target.trim();
        String key = buildKey(purpose, normalizedTarget);
        OtpEntry entry = otpStore.get(key);

        if (entry == null || entry.expiresAt().isBefore(LocalDateTime.now())) {
            otpStore.remove(key);
            throw new AppException(ErrorCode.OTP_EXPIRED);
        }

        if (!entry.code().equals(inputCode.trim())) {
            int nextAttempts = entry.wrongAttempts() + 1;
            if (nextAttempts >= MAX_WRONG_ATTEMPTS) {
                otpStore.remove(key);
                throw new AppException(ErrorCode.OTP_TOO_MANY_ATTEMPTS);
            }
            otpStore.put(key, new OtpEntry(entry.code(), entry.expiresAt(), entry.lastSentAt(), nextAttempts));
            throw new AppException(ErrorCode.OTP_INVALID);
        }

        // Xác thực thành công -> xóa OTP để không thể dùng lại
        otpStore.remove(key);
    }

    private void sendRealEmailOtp(String toEmail, OtpPurpose purpose, String code) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailUsername);
            helper.setTo(toEmail);
            helper.setSubject("[Feam] Mã xác thực OTP của bạn: " + code);

            String purposeLabel = switch (purpose) {
                case REGISTER -> "đăng ký tài khoản Feam";
                case FORGOT_PASSWORD -> "đặt lại mật khẩu Feam";
                case CHANGE_PASSWORD -> "đổi mật khẩu tài khoản Feam";
                case UPDATE_EMAIL -> "xác nhận thay đổi địa chỉ Email";
                case UPDATE_PHONE -> "xác nhận thay đổi số điện thoại";
            };

            String html = """
                    <div style="font-family: 'Segoe UI', Arial, sans-serif; max-width: 480px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 12px; background: #ffffff;">
                      <h2 style="color: #2563eb; margin: 0 0 12px;">feam.</h2>
                      <p style="color: #334155; font-size: 14px; line-height: 1.6;">
                        Xin chào, bạn vừa yêu cầu mã OTP để <strong>%s</strong>.
                      </p>
                      <div style="margin: 20px 0; padding: 16px; background: #eff6ff; border-radius: 10px; text-align: center;">
                        <span style="font-size: 28px; font-weight: 700; letter-spacing: 6px; color: #1d4ed8;">%s</span>
                      </div>
                      <p style="color: #64748b; font-size: 12.5px; line-height: 1.5; margin: 0;">
                        Mã có hiệu lực trong <strong>5 phút</strong>. Vui lòng không chia sẻ mã này cho bất kỳ ai.
                      </p>
                    </div>
                    """.formatted(purposeLabel, code);

            helper.setText(html, true);
            mailSender.send(message);
            log.info("Đã gửi email OTP thành công tới {} (purpose={})", toEmail, purpose);
        } catch (Exception e) {
            log.error("Lỗi gửi email OTP tới {}: {}", toEmail, e.getMessage(), e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    private String buildKey(OtpPurpose purpose, String target) {
        return purpose.name() + ":" + target.toLowerCase();
    }

    private String maskTarget(String target, boolean isEmail) {
        if (isEmail) {
            int at = target.indexOf('@');
            if (at <= 2) return "***" + target.substring(Math.max(at, 0));
            return target.substring(0, 2) + "***" + target.substring(at);
        }
        if (target.length() <= 4) return "****";
        return target.substring(0, 3) + "****" + target.substring(target.length() - 3);
    }
}
