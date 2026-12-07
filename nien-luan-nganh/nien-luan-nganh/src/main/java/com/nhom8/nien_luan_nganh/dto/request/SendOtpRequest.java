package com.nhom8.nien_luan_nganh.dto.request;

import com.nhom8.nien_luan_nganh.enums.OtpPurpose;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SendOtpRequest {
    private String identifier;

    @NotNull(message = "INVALID_INPUT")
    private OtpPurpose purpose;

    private String oldPassword;
}
