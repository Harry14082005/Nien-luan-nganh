package com.nhom8.nien_luan_nganh.dto.response;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminServiceStatusResponse {
    private String name;
    private String status;
    private Long responseTime;
    private String callsToday;
    private String successRate;
}
