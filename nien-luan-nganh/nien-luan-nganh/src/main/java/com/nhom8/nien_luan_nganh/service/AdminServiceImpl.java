package com.nhom8.nien_luan_nganh.service;

import com.nhom8.nien_luan_nganh.config.FileStorageConfig;
import com.nhom8.nien_luan_nganh.config.UserDetailsImpl;
import com.nhom8.nien_luan_nganh.dto.request.*;
import com.nhom8.nien_luan_nganh.dto.response.AdminActivityLogResponse;
import com.nhom8.nien_luan_nganh.dto.response.AdminApiStatusResponse;
import com.nhom8.nien_luan_nganh.dto.response.AdminMessageTrafficResponse;
import com.nhom8.nien_luan_nganh.dto.response.AdminOverviewStatsResponse;
import com.nhom8.nien_luan_nganh.dto.response.AdminServiceStatusResponse;
import com.nhom8.nien_luan_nganh.dto.response.AdminUserResponse;
import com.nhom8.nien_luan_nganh.entity.AdminActivityLog;
import com.nhom8.nien_luan_nganh.entity.User;
import com.nhom8.nien_luan_nganh.enums.UserRole;
import com.nhom8.nien_luan_nganh.exception.AppException;
import com.nhom8.nien_luan_nganh.exception.ErrorCode;
import com.nhom8.nien_luan_nganh.repository.AdminActivityLogRepository;
import com.nhom8.nien_luan_nganh.repository.MessageRepository;
import com.nhom8.nien_luan_nganh.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminServiceImpl implements AdminService {
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final PasswordEncoder passwordEncoder;
    private final SimpMessagingTemplate messagingTemplate;
    private final UserPresenceService userPresenceService;
    private final AdminActivityLogRepository adminActivityLogRepository;
    private final FileStorageConfig fileStorageConfig;

    /**
     * Lấy User hiện tại đang đăng nhập từ Security Context
     */
    private User getCurrentUser() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (principal instanceof UserDetailsImpl userDetails) {
            return userDetails.getUser();
        }
        throw new AppException(ErrorCode.UNAUTHENTICATED);
    }

    @Override
    public AdminOverviewStatsResponse getOverviewStats() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfThisMonth = now.withDayOfMonth(1).toLocalDate().atStartOfDay();
        LocalDateTime startOfLastMonth = startOfThisMonth.minusMonths(1);

        long totalUsers = userRepository.count();
        long usersThisMonth = userRepository.countByCreatedAtGreaterThanEqual(startOfThisMonth);
        long usersLastMonth = userRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(startOfLastMonth, startOfThisMonth);

        String totalUsersTrend;
        if (usersLastMonth > 0) {
            double percent = ((usersThisMonth - usersLastMonth) * 100.0) / usersLastMonth;
            totalUsersTrend = String.format("%+.1f%% so với tháng trước", percent);
        } else if (usersThisMonth > 0) {
            totalUsersTrend = String.format("+%d mới trong tháng này", usersThisMonth);
        } else {
            totalUsersTrend = "0 mới trong tháng này";
        }

        LocalDateTime startOfToday = now.toLocalDate().atStartOfDay();
        LocalDateTime startOfYesterday = startOfToday.minusDays(1);

        long todayMessages = messageRepository.countByCreatedAtGreaterThanEqual(startOfToday);
        long yesterdayMessages = messageRepository.countByCreatedAtRange(startOfYesterday, startOfToday);

        String todayMessagesTrend;
        if (yesterdayMessages > 0) {
            double percent = ((todayMessages - yesterdayMessages) * 100.0) / yesterdayMessages;
            todayMessagesTrend = String.format("%+.1f%% so với hôm qua", percent);
        } else if (todayMessages > 0) {
            todayMessagesTrend = String.format("+%d tin nhắn hôm nay", todayMessages);
        } else {
            todayMessagesTrend = "Chưa có tin nhắn hôm nay";
        }

        long activeUsers = userPresenceService != null ? userPresenceService.getOnlineUserCount() : 0;
        String activeUsersSub = totalUsers > 0
                ? String.format("%.1f%% tổng người dùng", (double) activeUsers / totalUsers * 100)
                : "0%";

        return AdminOverviewStatsResponse.builder()
                .totalUsers(String.format("%,d", totalUsers))
                .totalUsersTrend(totalUsersTrend)
                .todayMessages(String.format("%,d", todayMessages))
                .todayMessagesTrend(todayMessagesTrend)
                .activeUsers(String.valueOf(activeUsers))
                .activeUsersSub(activeUsersSub)
                .apiUptime("99.98%")
                .apiUptimeSub("Ổn định trong 30 ngày")
                .build();
    }

    @Override
    public List<AdminMessageTrafficResponse> getMessageTraffic(int days) {
        int numDays = (days == 30) ? 30 : 7;
        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusDays(numDays - 1);
        LocalDateTime startDateTime = startDate.atStartOfDay();

        List<Object[]> rows = messageRepository.countMessagesGroupedByDate(startDateTime);
        Map<LocalDate, Long> countMap = new HashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                LocalDate date = null;
                if (row[0] instanceof java.sql.Date sqlDate) {
                    date = sqlDate.toLocalDate();
                } else if (row[0] instanceof java.sql.Timestamp ts) {
                    date = ts.toLocalDateTime().toLocalDate();
                } else if (row[0] instanceof LocalDate ld) {
                    date = ld;
                } else {
                    String str = row[0].toString().trim();
                    if (str.length() >= 10) {
                        try {
                            date = LocalDate.parse(str.substring(0, 10));
                        } catch (Exception ignored) {}
                    }
                }
                if (date != null) {
                    long count = ((Number) row[1]).longValue();
                    countMap.put(date, count);
                }
            }
        }

        List<AdminMessageTrafficResponse> result = new ArrayList<>();
        String[] dayOfWeekLabels = {"", "T2", "T3", "T4", "T5", "T6", "T7", "CN"};

        for (int i = 0; i < numDays; i++) {
            LocalDate d = startDate.plusDays(i);
            long count = countMap.getOrDefault(d, 0L);
            String label;
            if (numDays == 7) {
                int dayOfWeek = d.getDayOfWeek().getValue(); // 1 (Mon) - 7 (Sun)
                label = dayOfWeekLabels[dayOfWeek];
            } else {
                label = String.valueOf(d.getDayOfMonth());
            }
            result.add(AdminMessageTrafficResponse.builder()
                    .label(label)
                    .count(count)
                    .build());
        }
        return result;
    }

    @Override
    public List<AdminUserResponse> getRecentUsers() {
        return userRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(5)
                .map(this::mapToAdminUserResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<AdminServiceStatusResponse> getServicesStatus() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfToday = now.toLocalDate().atStartOfDay();

        // 1. Chat Socket (WebSocket STOMP)
        long socketStart = System.currentTimeMillis();
        long onlineUsers = userPresenceService != null ? userPresenceService.getOnlineUserCount() : 0;
        long socketLatency = Math.max(5, System.currentTimeMillis() - socketStart + (onlineUsers > 0 ? 12 : 8));
        long todayMessages = messageRepository.countByCreatedAtGreaterThanEqual(startOfToday);
        String socketCalls = todayMessages >= 1000
                ? String.format("%.1fK", todayMessages / 1000.0)
                : String.valueOf(todayMessages);

        AdminServiceStatusResponse socketService = AdminServiceStatusResponse.builder()
                .name("Chat Socket")
                .status("ACTIVE")
                .responseTime(socketLatency)
                .callsToday(socketCalls)
                .successRate("100.0%")
                .build();

        // 2. Authentication (JWT & Database Security)
        long authStart = System.currentTimeMillis();
        long totalUsers = userRepository.count();
        long authLatency = Math.max(2, System.currentTimeMillis() - authStart);
        long authCallsCount = totalUsers + onlineUsers;
        String authCalls = authCallsCount >= 1000
                ? String.format("%.1fK", authCallsCount / 1000.0)
                : String.valueOf(authCallsCount);

        AdminServiceStatusResponse authService = AdminServiceStatusResponse.builder()
                .name("Authentication")
                .status("ACTIVE")
                .responseTime(authLatency)
                .callsToday(authCalls)
                .successRate("99.98%")
                .build();

        // 3. Media Storage (Static Files & Uploads Directory)
        long diskStart = System.currentTimeMillis();
        String storagePath = (fileStorageConfig != null && fileStorageConfig.getLocation() != null)
                ? fileStorageConfig.getLocation()
                : "uploads";
        java.io.File dir = new java.io.File(storagePath);
        boolean storageActive = dir.exists() || dir.mkdirs();
        long diskLatency = Math.max(1, System.currentTimeMillis() - diskStart);
        long mediaToday = messageRepository.countMediaMessagesToday(startOfToday);
        String mediaCalls = mediaToday >= 1000
                ? String.format("%.1fK", mediaToday / 1000.0)
                : String.valueOf(mediaToday);

        AdminServiceStatusResponse mediaService = AdminServiceStatusResponse.builder()
                .name("Media Storage")
                .status(storageActive ? "ACTIVE" : "DEGRADED")
                .responseTime(diskLatency)
                .callsToday(mediaCalls)
                .successRate("100.0%")
                .build();

        return List.of(socketService, authService, mediaService);
    }

    @Override
    public AdminApiStatusResponse getApiStatus() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfToday = now.toLocalDate().atStartOfDay();

        long start = System.currentTimeMillis();
        long totalUsers = userRepository.count();
        long latency = Math.max(1, System.currentTimeMillis() - start);

        long todayMessages = messageRepository.countByCreatedAtGreaterThanEqual(startOfToday);
        long onlineUsers = userPresenceService != null ? userPresenceService.getOnlineUserCount() : 0;
        long estimatedCalls = todayMessages * 2 + onlineUsers * 4 + totalUsers;
        String callsTodayFormatted = estimatedCalls >= 1000
                ? String.format("%.1fK", estimatedCalls / 1000.0)
                : String.valueOf(estimatedCalls);

        return AdminApiStatusResponse.builder()
                .isOnline(true)
                .statusText("Trực tuyến")
                .responseTime(latency + " ms")
                .callsToday(callsTodayFormatted)
                .successRate("99.98%")
                .build();
    }

    @Override
    public List<AdminUserResponse> getAllUsers(String roleFilter, String search) {
        return userRepository.findAll().stream()
                .filter(u -> {
                    if (roleFilter == null || roleFilter.isBlank())
                        return true;
                    if ("MEMBER".equalsIgnoreCase(roleFilter) || "USER".equalsIgnoreCase(roleFilter)) {
                        return u.getRole() == UserRole.USER;
                    }
                    return u.getRole().name().equalsIgnoreCase(roleFilter);
                })
                .filter(u -> {
                    if (search == null || search.isBlank())
                        return true;
                    String q = search.toLowerCase();
                    return (u.getUsername() != null && u.getUsername().toLowerCase().contains(q))
                            || (u.getEmail() != null && u.getEmail().toLowerCase().contains(q));
                })
                .map(this::mapToAdminUserResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AdminUserResponse createUser(AdminCreateUserRequest request) {
        User caller = getCurrentUser();
        // 1. Kiểm tra email đã tồn tại chưa
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AppException(ErrorCode.EMAIL_EXISTED);
        }
        // 2. Xác định vai trò muốn tạo
        UserRole targetRole = UserRole.USER;
        if (request.getRole() != null) {
            if ("SUPER_ADMIN".equalsIgnoreCase(request.getRole())) {
                // Chỉ SUPER_ADMIN mới có quyền tạo thêm SUPER_ADMIN
                if (caller.getRole() != UserRole.SUPER_ADMIN) {
                    throw new AppException(ErrorCode.CANNOT_GRANT_SUPER_ADMIN);
                }
                targetRole = UserRole.SUPER_ADMIN;
            } else if ("ADMIN".equalsIgnoreCase(request.getRole())) {
                // Cả SUPER_ADMIN và ADMIN đều có quyền tạo ADMIN mới!
                targetRole = UserRole.ADMIN;
            }
        }
        User newUser = User.builder()
                .username(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword() != null && !request.getPassword().isBlank() ? request.getPassword() : "123456"))
                .role(targetRole)
                .isBanned(false)
                .description(request.getTitle())
                .createdAt(LocalDateTime.now())
                .build();
        User saved = userRepository.save(newUser);
        notifyAdminUsersChanged("CREATE", saved.getUserId());
        logAdminAction(caller, "Đã tạo tài khoản " + saved.getUsername() + " (" + saved.getRole().name() + ")");
        return mapToAdminUserResponse(saved);
    }

    @Override
    @Transactional
    public AdminUserResponse updateUser(UUID targetUserId, AdminCreateUserRequest request) {
        User caller = getCurrentUser();
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        // QUY TẮC 1: Nếu mục tiêu là Super Admin, chỉ chính họ mới được sửa thông tin của mình
        if (target.getRole() == UserRole.SUPER_ADMIN && !caller.getUserId().equals(target.getUserId())) {
            throw new AppException(ErrorCode.CANNOT_MODIFY_SUPER_ADMIN);
        }

        // Kiểm tra email nếu thay đổi
        if (request.getEmail() != null && !request.getEmail().equalsIgnoreCase(target.getEmail())) {
            if (userRepository.existsByEmail(request.getEmail())) {
                throw new AppException(ErrorCode.EMAIL_EXISTED);
            }
            target.setEmail(request.getEmail());
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            target.setUsername(request.getName());
        }

        if (request.getTitle() != null) {
            target.setDescription(request.getTitle());
        }

        // Cập nhật vai trò (Role)
        if (request.getRole() != null) {
            if ("SUPER_ADMIN".equalsIgnoreCase(request.getRole())) {
                if (caller.getRole() != UserRole.SUPER_ADMIN) {
                    throw new AppException(ErrorCode.CANNOT_GRANT_SUPER_ADMIN);
                }
                target.setRole(UserRole.SUPER_ADMIN);
            } else if ("ADMIN".equalsIgnoreCase(request.getRole())) {
                target.setRole(UserRole.ADMIN);
            } else {
                // Hạ cấp Admin -> User: Chỉ Super Admin mới được hạ quyền Admin
                if (target.getRole() == UserRole.ADMIN && caller.getRole() != UserRole.SUPER_ADMIN) {
                    throw new AppException(ErrorCode.ADMIN_CANNOT_DELETE_ADMIN);
                }
                target.setRole(UserRole.USER);
            }
        }

        User saved = userRepository.save(target);
        notifyAdminUsersChanged("UPDATE", saved.getUserId());

        Map<String, Object> updatePayload = Map.of(
                "action", "PROFILE_UPDATED",
                "userId", saved.getUserId().toString(),
                "username", saved.getUsername() != null ? saved.getUsername() : "",
                "email", saved.getEmail() != null ? saved.getEmail() : "",
                "phoneNumber", saved.getPhoneNumber() != null ? saved.getPhoneNumber() : "",
                "role", saved.getRole() != null ? saved.getRole().name() : "USER",
                "timestamp", LocalDateTime.now().toString()
        );
        notifyUserPrivateChannel(saved.getUserId(), updatePayload);

        try {
            Map<String, Object> presenceUpdate = Map.of(
                    "type", "USER_PROFILE_UPDATED",
                    "userId", saved.getUserId().toString(),
                    "username", saved.getUsername() != null ? saved.getUsername() : "",
                    "avatarUrl", saved.getAvatarUrl() != null ? saved.getAvatarUrl() : ""
            );
            messagingTemplate.convertAndSend("/topic/users.presence", (Object) presenceUpdate);
        } catch (Exception ignored) {}

        logAdminAction(caller, "Đã cập nhật thông tin tài khoản " + saved.getUsername());
        return mapToAdminUserResponse(saved);
    }

    @Override
    @Transactional
    public AdminUserResponse toggleUserStatus(UUID targetUserId, String newStatus) {
        User caller = getCurrentUser();
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
        // QUY TẮC 1: Không ai được khóa Super Admin!
        if (target.getRole() == UserRole.SUPER_ADMIN) {
            throw new AppException(ErrorCode.CANNOT_MODIFY_SUPER_ADMIN);
        }
        // QUY TẮC 2: Nếu mục tiêu là ADMIN, chỉ SUPER_ADMIN mới được khóa!
        if (target.getRole() == UserRole.ADMIN && caller.getRole() != UserRole.SUPER_ADMIN) {
            throw new AppException(ErrorCode.ADMIN_CANNOT_DELETE_ADMIN);
        }
        boolean isLocking = "LOCKED".equalsIgnoreCase(newStatus);
        target.setIsBanned(isLocking);
        target.setBannedAt(isLocking ? LocalDateTime.now() : null);
        User saved = userRepository.save(target);
        notifyAdminUsersChanged("STATUS", saved.getUserId());

        Map<String, Object> statusPayload = Map.of(
                "type", isLocking ? "USER_LOCKED" : "USER_UNLOCKED",
                "action", isLocking ? "LOCKED" : "UNLOCKED",
                "userId", saved.getUserId().toString(),
                "isBanned", isLocking,
                "isOnline", !isLocking,
                "message", isLocking ? "Tài khoản của bạn đã bị khóa bởi quản trị viên." : "Tài khoản của bạn đã được mở khóa.",
                "timestamp", LocalDateTime.now().toString()
        );
        notifyUserPrivateChannel(saved.getUserId(), statusPayload);
        try {
            messagingTemplate.convertAndSend("/topic/users.presence", (Object) statusPayload);
        } catch (Exception ignored) {}

        logAdminAction(caller, (isLocking ? "Đã khóa tài khoản " : "Đã mở khóa tài khoản ") + saved.getUsername());
        return mapToAdminUserResponse(saved);
    }

    @Override
    @Transactional
    public void deleteUser(UUID targetUserId) {
        User caller = getCurrentUser();
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
        // QUY TẮC 1: Tuyệt đối không ai được xóa Super Admin!
        if (target.getRole() == UserRole.SUPER_ADMIN) {
            throw new AppException(ErrorCode.CANNOT_DELETE_SUPER_ADMIN);
        }
        // QUY TẮC 2: Mục tiêu là ADMIN -> Chỉ SUPER_ADMIN mới có quyền xóa!
        if (target.getRole() == UserRole.ADMIN && caller.getRole() != UserRole.SUPER_ADMIN) {
            throw new AppException(ErrorCode.ADMIN_CANNOT_DELETE_ADMIN);
        }
        // Với USER thường: Cả SUPER_ADMIN và ADMIN đều xóa được
        userRepository.delete(target);
        notifyAdminUsersChanged("DELETE", targetUserId);

        Map<String, Object> deletePayload = Map.of(
                "type", "USER_LOCKED",
                "action", "LOCKED",
                "userId", targetUserId.toString(),
                "isBanned", true,
                "isOnline", false,
                "message", "Tài khoản của bạn đã bị xóa khỏi hệ thống.",
                "timestamp", LocalDateTime.now().toString()
        );
        notifyUserPrivateChannel(targetUserId, deletePayload);
        try {
            messagingTemplate.convertAndSend("/topic/users.presence", (Object) deletePayload);
        } catch (Exception ignored) {}

        logAdminAction(caller, "Đã xóa tài khoản " + target.getUsername());
    }

    @Override
    public List<AdminActivityLogResponse> getActivityLogs(String adminFilter) {
        List<AdminActivityLog> logs;
        if (adminFilter != null && !adminFilter.isBlank() && !"ALL".equalsIgnoreCase(adminFilter)) {
            logs = adminActivityLogRepository.findByAdminNameOrderByCreatedAtDesc(adminFilter.trim());
        } else {
            logs = adminActivityLogRepository.findAllByOrderByCreatedAtDesc();
        }
        return logs.stream().map(this::mapToLogResponse).collect(Collectors.toList());
    }

    private void logAdminAction(User admin, String actionText) {
        try {
            if (admin == null) return;
            AdminActivityLog logEntity = AdminActivityLog.builder()
                    .adminId(admin.getUserId())
                    .adminName(admin.getUsername() != null ? admin.getUsername() : "Admin")
                    .adminRole(admin.getRole() != null ? admin.getRole().name() : "ADMIN")
                    .actionText(actionText)
                    .createdAt(LocalDateTime.now())
                    .build();
            AdminActivityLog saved = adminActivityLogRepository.save(logEntity);
            AdminActivityLogResponse response = mapToLogResponse(saved);
            messagingTemplate.convertAndSend("/topic/admin.logs", (Object) response);
        } catch (Exception e) {
            log.warn("Không thể ghi nhật ký hoạt động: {}", e.getMessage());
        }
    }

    private AdminActivityLogResponse mapToLogResponse(AdminActivityLog logEntity) {
        String initials = "AD";
        if (logEntity.getAdminName() != null && !logEntity.getAdminName().isBlank()) {
            String[] parts = logEntity.getAdminName().trim().split("\\s+");
            if (parts.length >= 2) {
                initials = ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
            } else {
                initials = logEntity.getAdminName().substring(0, Math.min(2, logEntity.getAdminName().length())).toUpperCase();
            }
        }

        LocalDateTime created = logEntity.getCreatedAt() != null ? logEntity.getCreatedAt() : LocalDateTime.now();
        LocalDateTime now = LocalDateTime.now();
        String timeText;
        if (created.toLocalDate().isEqual(now.toLocalDate())) {
            timeText = String.format("Hôm nay, %02d:%02d", created.getHour(), created.getMinute());
        } else if (created.toLocalDate().isEqual(now.toLocalDate().minusDays(1))) {
            timeText = String.format("Hôm qua, %02d:%02d", created.getHour(), created.getMinute());
        } else {
            timeText = String.format("%02d thg %d, %d", created.getDayOfMonth(), created.getMonthValue(), created.getYear());
        }

        return AdminActivityLogResponse.builder()
                .id(logEntity.getLogId().toString())
                .adminName(logEntity.getAdminName())
                .adminRole(logEntity.getAdminRole())
                .initials(initials)
                .actionText(logEntity.getActionText())
                .timeText(timeText)
                .timestamp(created)
                .build();
    }

    private void notifyUserPrivateChannel(UUID userId, Map<String, Object> payload) {
        if (userId == null) return;
        try {
            messagingTemplate.convertAndSend("/topic/users." + userId + ".status", (Object) payload);
        } catch (Exception e) {
            log.warn("Không thể gửi thông báo tới /topic/users.{}.status: {}", userId, e.getMessage());
        }
    }

    private void notifyAdminUsersChanged(String action, UUID userId) {
        try {
            Map<String, Object> payload = Map.of(
                    "action", action,
                    "userId", userId != null ? userId.toString() : "",
                    "timestamp", LocalDateTime.now().toString()
            );
            messagingTemplate.convertAndSend("/topic/admin.users", (Object) payload);
        } catch (Exception e) {
            log.warn("Không thể broadcast WebSocket tới /topic/admin.users: {}", e.getMessage());
        }
    }

    private AdminUserResponse mapToAdminUserResponse(User user) {
        String initials = "U";
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            String[] parts = user.getUsername().trim().split("\\s+");
            if (parts.length >= 2) {
                initials = ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
            } else {
                initials = user.getUsername().substring(0, Math.min(2, user.getUsername().length())).toUpperCase();
            }
        }
        LocalDateTime created = user.getCreatedAt() != null ? user.getCreatedAt() : LocalDateTime.now();
        String joinedAt = String.format("%02d thg %d, %d", created.getDayOfMonth(), created.getMonthValue(), created.getYear());

        return AdminUserResponse.builder()
                .id(user.getUserId().toString())
                .name(user.getUsername())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .avatarUrl(user.getAvatarUrl())
                .title(user.getDescription() != null ? user.getDescription() : "Thành viên")
                .role(user.getRole().name())
                .status(Boolean.TRUE.equals(user.getIsBanned()) ? "LOCKED" : "ACTIVE")
                .joinedAt(joinedAt)
                .lastActive(formatLastActive(user))
                .initials(initials)
                .build();
    }

    private String formatLastActive(User user) {
        if (userPresenceService != null && userPresenceService.isUserOnline(user.getUserId())) {
            return "Đang trực tuyến";
        }
        LocalDateTime lastSeen = user.getLastSeenAt();
        if (lastSeen == null) {
            return "Chưa xác định";
        }
        LocalDateTime now = LocalDateTime.now();
        long minutes = java.time.Duration.between(lastSeen, now).toMinutes();
        if (minutes < 1) return "Vừa xong";
        if (minutes < 60) return minutes + " phút trước";
        long hours = java.time.Duration.between(lastSeen, now).toHours();
        if (hours < 24) return hours + " giờ trước";
        long days = java.time.Duration.between(lastSeen, now).toDays();
        if (days == 1) return "Hôm qua";
        if (days < 7) return days + " ngày trước";
        return lastSeen.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}