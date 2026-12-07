package com.nhom8.nien_luan_nganh.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendOtpResponse {
    private String channel;         // EMAIL hoặc SMS_DEMO
    private String maskedTarget;    // Email/SĐT đã che bớt ký tự
    private int expiresInSeconds;   // Thời hạn OTP (mặc định 300 giây)
    private String demoOtp;         // Chỉ trả về ở chế độ SMS_DEMO (hoặc khi SMTP chưa cấu hình) để test
}
