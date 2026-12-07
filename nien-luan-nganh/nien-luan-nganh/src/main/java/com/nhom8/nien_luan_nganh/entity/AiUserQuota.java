package com.nhom8.nien_luan_nganh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_user_quotas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiUserQuota {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "ai_blocked", nullable = false)
    private boolean aiBlocked;

    @Column(name = "custom_daily_token_limit")
    private Long customDailyTokenLimit;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

