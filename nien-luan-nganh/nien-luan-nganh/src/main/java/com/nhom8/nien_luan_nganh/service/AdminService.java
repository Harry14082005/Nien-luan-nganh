package com.nhom8.nien_luan_nganh.service;

import com.nhom8.nien_luan_nganh.dto.request.AdminCreateUserRequest;
import com.nhom8.nien_luan_nganh.dto.response.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface AdminService {
    AdminOverviewStatsResponse getOverviewStats();

    List<AdminMessageTrafficResponse> getMessageTraffic(int days);

    List<AdminServiceStatusResponse> getServicesStatus();

    AdminApiStatusResponse getApiStatus();

    List<AdminUserResponse> getRecentUsers();

    List<AdminUserResponse> getAllUsers(String role, String search);

    AdminUserResponse createUser(AdminCreateUserRequest request);

    AdminUserResponse updateUser(UUID targetUserId, AdminCreateUserRequest request);

    AdminUserResponse toggleUserStatus(UUID targetUserId, String status);

    void deleteUser(UUID targetUserId);

    Map<String, Object> resetUserPassword(UUID targetUserId);

    Map<String, Object> testIntegration(String service);

    Map<String, Object> getAiUsageOverview(String range);

    Map<String, Object> updateAiQuotaConfig(Map<String, Object> body);

    Map<String, Object> updateUserAiQuota(UUID targetUserId, Map<String, Object> body);

    List<AdminActivityLogResponse> getActivityLogs(String adminFilter);
}