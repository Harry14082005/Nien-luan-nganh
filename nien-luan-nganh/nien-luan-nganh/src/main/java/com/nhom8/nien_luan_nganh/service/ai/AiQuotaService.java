package com.nhom8.nien_luan_nganh.service.ai;

import com.nhom8.nien_luan_nganh.config.AiPricingProperties;
import com.nhom8.nien_luan_nganh.entity.AiQuotaConfig;
import com.nhom8.nien_luan_nganh.entity.AiUsageLog;
import com.nhom8.nien_luan_nganh.entity.AiUserQuota;
import com.nhom8.nien_luan_nganh.enums.AiUsageStatus;
import com.nhom8.nien_luan_nganh.exception.AppException;
import com.nhom8.nien_luan_nganh.exception.ErrorCode;
import com.nhom8.nien_luan_nganh.repository.AiQuotaConfigRepository;
import com.nhom8.nien_luan_nganh.repository.AiUsageLogRepository;
import com.nhom8.nien_luan_nganh.repository.AiUserQuotaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiQuotaService {

    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AiUsageLogRepository usageLogRepository;
    private final AiQuotaConfigRepository quotaConfigRepository;
    private final AiUserQuotaRepository userQuotaRepository;
    private final AiPricingProperties pricingProperties;

    public LocalDateTime startOfToday() {
        return LocalDate.now(VN_ZONE).atStartOfDay();
    }

    public LocalDateTime startOfMonth() {
        return LocalDate.now(VN_ZONE).withDayOfMonth(1).atStartOfDay();
    }

    public AiQuotaConfig getOrCreateConfig() {
        return quotaConfigRepository.findById(1L).orElseGet(() -> {
            AiQuotaConfig defaults = AiQuotaConfig.builder()
                    .id(1L)
                    .dailyTokenLimitPerUser(50_000L)
                    .monthlyBudgetUsd(new BigDecimal("10.00"))
                    .warningThresholdPercent(80)
                    .allowBudgetOverride(false)
                    .updatedAt(LocalDateTime.now(VN_ZONE))
                    .build();
            return quotaConfigRepository.save(defaults);
        });
    }

    public void checkQuotaBeforeCall(UUID userId, String feature, String model) {
        AiQuotaConfig config = getOrCreateConfig();

        if (userId != null) {
            AiUserQuota userQuota = userQuotaRepository.findById(userId).orElse(null);
            if (userQuota != null && userQuota.isAiBlocked()) {
                recordUsageSafe(userId, feature, model, AiUsageStatus.BLOCKED, 0, 0, 0, 0, ErrorCode.AI_USER_BLOCKED.name());
                throw new AppException(ErrorCode.AI_USER_BLOCKED);
            }

            long effectiveDailyLimit = (userQuota != null && userQuota.getCustomDailyTokenLimit() != null)
                    ? userQuota.getCustomDailyTokenLimit()
                    : config.getDailyTokenLimitPerUser();

            long usedToday = usageLogRepository.sumUserSuccessTokensSince(userId, startOfToday());
            if (usedToday >= effectiveDailyLimit) {
                recordUsageSafe(userId, feature, model, AiUsageStatus.BLOCKED, 0, 0, 0, 0, ErrorCode.AI_DAILY_QUOTA_EXCEEDED.name());
                throw new AppException(ErrorCode.AI_DAILY_QUOTA_EXCEEDED);
            }
        }

        if (!config.isAllowBudgetOverride()) {
            BigDecimal monthCost = usageLogRepository.sumGlobalSuccessCostSince(startOfMonth());
            if (monthCost != null && monthCost.compareTo(config.getMonthlyBudgetUsd()) >= 0) {
                recordUsageSafe(userId, feature, model, AiUsageStatus.BLOCKED, 0, 0, 0, 0, ErrorCode.AI_GLOBAL_BUDGET_EXCEEDED.name());
                throw new AppException(ErrorCode.AI_GLOBAL_BUDGET_EXCEEDED);
            }
        }
    }

    public void recordUsageSafe(
            UUID userId,
            String feature,
            String model,
            AiUsageStatus status,
            int promptTokens,
            int completionTokens,
            int totalTokens,
            long latencyMs,
            String errorCode
    ) {
        try {
            BigDecimal cost = status == AiUsageStatus.SUCCESS
                    ? pricingProperties.calculateCostUsd(model, promptTokens, completionTokens)
                    : BigDecimal.ZERO;

            AiUsageLog entry = AiUsageLog.builder()
                    .userId(userId)
                    .feature(feature != null ? feature : "GENERAL")
                    .model(model != null ? model : "unknown")
                    .status(status)
                    .promptTokens(Math.max(0, promptTokens))
                    .completionTokens(Math.max(0, completionTokens))
                    .totalTokens(Math.max(0, totalTokens))
                    .estimatedCostUsd(cost)
                    .latencyMs(Math.max(0, latencyMs))
                    .errorCode(errorCode)
                    .createdAt(LocalDateTime.now(VN_ZONE))
                    .build();

            usageLogRepository.save(entry);
        } catch (Exception e) {
            log.warn("Không thể ghi ai_usage_logs (bỏ qua để không ảnh hưởng phản hồi AI): {}", e.getMessage());
        }
    }
}

