package com.nhom8.nien_luan_nganh.dto.response;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminApiStatusResponse {
    private Boolean isOnline;
    private String statusText;
    private String responseTime;
    private String callsToday;
    private String successRate;
}
