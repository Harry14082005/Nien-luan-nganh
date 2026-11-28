package com.nhom8.nien_luan_nganh.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminUpdateUserStatusRequest {
    private String status; // "ACTIVE" hoặc "LOCKED"
}