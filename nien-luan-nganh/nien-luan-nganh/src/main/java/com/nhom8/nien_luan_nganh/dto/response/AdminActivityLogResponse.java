package com.nhom8.nien_luan_nganh.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminActivityLogResponse {
    private String id;
    private String adminName;
    private String adminRole;
    private String initials;
    private String actionText;
    private String timeText;
    private LocalDateTime timestamp;
}
