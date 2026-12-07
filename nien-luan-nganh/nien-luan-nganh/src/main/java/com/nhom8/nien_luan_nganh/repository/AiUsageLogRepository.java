package com.nhom8.nien_luan_nganh.repository;

import com.nhom8.nien_luan_nganh.entity.AiUsageLog;
import com.nhom8.nien_luan_nganh.enums.AiUsageStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, UUID> {

    @Query("SELECT COALESCE(SUM(l.totalTokens), 0) FROM AiUsageLog l WHERE l.userId = :userId AND l.status = com.nhom8.nien_luan_nganh.enums.AiUsageStatus.SUCCESS AND l.createdAt >= :since")
    long sumUserSuccessTokensSince(@Param("userId") UUID userId, @Param("since") LocalDateTime since);

    @Query("SELECT COALESCE(SUM(l.estimatedCostUsd), 0) FROM AiUsageLog l WHERE l.status = com.nhom8.nien_luan_nganh.enums.AiUsageStatus.SUCCESS AND l.createdAt >= :since")
    BigDecimal sumGlobalSuccessCostSince(@Param("since") LocalDateTime since);

    @Query("SELECT COALESCE(SUM(l.totalTokens), 0) FROM AiUsageLog l WHERE l.status = com.nhom8.nien_luan_nganh.enums.AiUsageStatus.SUCCESS AND l.createdAt >= :since")
    long sumGlobalSuccessTokensSince(@Param("since") LocalDateTime since);

    long countByCreatedAtGreaterThanEqual(LocalDateTime since);

    long countByStatusAndCreatedAtGreaterThanEqual(AiUsageStatus status, LocalDateTime since);

    @Query("SELECT COALESCE(AVG(l.latencyMs), 0) FROM AiUsageLog l WHERE l.createdAt >= :since AND l.status <> com.nhom8.nien_luan_nganh.enums.AiUsageStatus.BLOCKED")
    double avgLatencySince(@Param("since") LocalDateTime since);

    @Query("SELECT l.userId, COUNT(l), COALESCE(SUM(l.totalTokens), 0), COALESCE(SUM(l.estimatedCostUsd), 0) " +
           "FROM AiUsageLog l " +
           "WHERE l.userId IS NOT NULL AND l.status = com.nhom8.nien_luan_nganh.enums.AiUsageStatus.SUCCESS AND l.createdAt >= :since " +
           "GROUP BY l.userId " +
           "ORDER BY COALESCE(SUM(l.totalTokens), 0) DESC")
    List<Object[]> findTopUsersSince(@Param("since") LocalDateTime since);

    List<AiUsageLog> findByStatusAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(AiUsageStatus status, LocalDateTime since);
}

