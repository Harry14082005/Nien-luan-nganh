package com.nhom8.nien_luan_nganh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_quota_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiQuotaConfig {

    @Id
    private Long id;

    @Column(name = "daily_token_limit_per_user", nullable = false)
    private long dailyTokenLimitPerUser;

    @Column(name = "monthly_budget_usd", precision = 10, scale = 2, nullable = false)
    private BigDecimal monthlyBudgetUsd;

    @Column(name = "warning_threshold_percent", nullable = false)
    private int warningThresholdPercent;

    @Column(name = "allow_budget_override", nullable = false)
    private boolean allowBudgetOverride;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

