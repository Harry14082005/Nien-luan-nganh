package com.nhom8.nien_luan_nganh.dto.response;

import lombok.*;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor

public class AdminUserResponse {
    private String id;
    private String name;
    private String email;
    private String phoneNumber;
    private String avatarUrl;
    private String title;
    private String role; // SUPER_ADMIN, ADMIN
    private String status;
    private String joinedAt;
    private String lastActive;
    private String initials;
}