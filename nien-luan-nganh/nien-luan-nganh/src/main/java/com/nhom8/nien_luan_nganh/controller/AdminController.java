package com.nhom8.nien_luan_nganh.controller;

import com.nhom8.nien_luan_nganh.dto.request.*;
import com.nhom8.nien_luan_nganh.dto.response.*;
import com.nhom8.nien_luan_nganh.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
// Yêu cầu quyền: Bắt buộc phải là ADMIN hoặc SUPER_ADMIN mới được vào
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminController {

    private final AdminService adminService;

    // --- 1. Tổng quan hệ thống ---
    @GetMapping("/overview/stats")
    public ApiResponse<AdminOverviewStatsResponse> getStats() {
        return ApiResponse.success(adminService.getOverviewStats());
    }

    @GetMapping("/overview/recent-users")
    public ApiResponse<List<AdminUserResponse>> getRecentUsers() {
        return ApiResponse.success(adminService.getRecentUsers());
    }

    @GetMapping("/overview/traffic")
    public ApiResponse<List<AdminMessageTrafficResponse>> getMessageTraffic(
            @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.success(adminService.getMessageTraffic(days));
    }

    @GetMapping("/config/services")
    public ApiResponse<List<AdminServiceStatusResponse>> getServicesStatus() {
        return ApiResponse.success(adminService.getServicesStatus());
    }

    @GetMapping("/overview/api-status")
    public ApiResponse<AdminApiStatusResponse> getApiStatus() {
        return ApiResponse.success(adminService.getApiStatus());
    }

    // --- 2. Quản lý Người dùng & Phân quyền ---
    @GetMapping("/users")
    public ApiResponse<List<AdminUserResponse>> getAllUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String search) {
        return ApiResponse.success(adminService.getAllUsers(role, search));
    }

    @PostMapping("/users")
    public ApiResponse<AdminUserResponse> createUser(@Valid @RequestBody AdminCreateUserRequest request) {
        return ApiResponse.success(adminService.createUser(request), "Tạo người dùng thành công");
    }

    @PutMapping("/users/{userId}")
    public ApiResponse<AdminUserResponse> updateUser(
            @PathVariable UUID userId,
            @RequestBody AdminCreateUserRequest request) {
        return ApiResponse.success(adminService.updateUser(userId, request), "Cập nhật người dùng thành công");
    }

    @PutMapping("/users/{userId}/status")
    public ApiResponse<AdminUserResponse> toggleUserStatus(
            @PathVariable UUID userId,
            @RequestBody AdminUpdateUserStatusRequest request) {
        return ApiResponse.success(adminService.toggleUserStatus(userId, request.getStatus()),
                "Cập nhật trạng thái thành công");
    }

    @DeleteMapping("/users/{userId}")
    public ApiResponse<Void> deleteUser(@PathVariable UUID userId) {
        adminService.deleteUser(userId);
        return ApiResponse.message("Xóa người dùng thành công");
    }

    @PostMapping("/users/{userId}/reset-password")
    public ApiResponse<java.util.Map<String, Object>> resetUserPassword(@PathVariable UUID userId) {
        return ApiResponse.success(adminService.resetUserPassword(userId), "Khôi phục mật khẩu thành công");
    }

    @PostMapping("/integrations/test")
    public ApiResponse<java.util.Map<String, Object>> testIntegration(@RequestParam String service) {
        return ApiResponse.success(adminService.testIntegration(service), "Kiểm tra dịch vụ hoàn tất");
    }

    @GetMapping("/ai/usage")
    public ApiResponse<java.util.Map<String, Object>> getAiUsageOverview(
            @RequestParam(defaultValue = "today") String range) {
        return ApiResponse.success(adminService.getAiUsageOverview(range), "Lấy thống kê AI thành công");
    }

    @PutMapping("/ai/config")
    public ApiResponse<java.util.Map<String, Object>> updateAiQuotaConfig(
            @RequestBody java.util.Map<String, Object> body) {
        return ApiResponse.success(adminService.updateAiQuotaConfig(body), "Cập nhật cấu hình quota AI thành công");
    }

    @PutMapping("/ai/users/{userId}")
    public ApiResponse<java.util.Map<String, Object>> updateUserAiQuota(
            @PathVariable UUID userId,
            @RequestBody java.util.Map<String, Object> body) {
        return ApiResponse.success(adminService.updateUserAiQuota(userId, body), "Cập nhật quyền AI người dùng thành công");
    }

    // --- 3. Bảo mật & Nhật ký hoạt động ---
    @GetMapping("/security/logs")
    public ApiResponse<List<AdminActivityLogResponse>> getActivityLogs(
            @RequestParam(required = false) String admin) {
        return ApiResponse.success(adminService.getActivityLogs(admin));
    }
}