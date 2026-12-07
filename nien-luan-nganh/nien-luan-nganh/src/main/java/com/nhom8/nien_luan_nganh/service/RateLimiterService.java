package com.nhom8.nien_luan_nganh.service;

import com.nhom8.nien_luan_nganh.exception.AppException;
import com.nhom8.nien_luan_nganh.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * V1: Giới hạn tần suất gửi tin nhắn & yêu cầu Trợ lý AI (Sliding Window).
 * - Tin nhắn chat thông thường: mặc định tối đa 20 tin / 60 giây / người dùng
 * - Yêu cầu trợ lý AI: mặc định tối đa 5 yêu cầu / 60 giây / người dùng
 * Các ngưỡng có thể điều chỉnh qua application.properties (app.rate-limit.*).
 */
@Service
@Slf4j
public class RateLimiterService {

    @Value("${app.rate-limit.window-seconds:60}")
    private long windowSeconds;

    @Value("${app.rate-limit.chat-max-per-window:20}")
    private int chatMaxPerWindow;

    @Value("${app.rate-limit.ai-max-per-window:5}")
    private int aiMaxPerWindow;

    private final Map<String, Deque<Long>> requestTimestamps = new ConcurrentHashMap<>();

    /**
     * Kiểm tra giới hạn tần suất gửi tin nhắn chat thông thường (mặc định 20 tin /
     * phút / user).
     */
    /**
     * Kiểm tra giới hạn tần suất gửi tin nhắn chat thông thường theo từng phòng (mặc định 20 tin / phút / user / phòng).
     */
    public void checkChatRateLimit(UUID userId, UUID roomId) {
        String key = roomId != null ? "CHAT:" + userId + ":" + roomId : "CHAT:" + userId;
        checkLimit(key, chatMaxPerWindow);
    }

    public void checkChatRateLimit(UUID userId) {
        checkLimit("CHAT:" + userId, chatMaxPerWindow);
    }

    /**
     * Kiểm tra giới hạn tần suất gọi Trợ lý AI (mặc định 5 yêu cầu / phút / user).
     */
    public void checkAiRateLimit(UUID userId) {
        checkLimit("AI:" + userId, aiMaxPerWindow);
    }

    /**
     * Giữ tương thích ngược với các chỗ đang gọi checkRateLimit(userId) cho AI.
     */
    public void checkRateLimit(UUID userId) {
        checkAiRateLimit(userId);
    }

    private void checkLimit(String bucketKey, int maxRequests) {
        long now = System.currentTimeMillis();
        long windowMs = Math.max(windowSeconds, 1L) * 1000L;
        Deque<Long> timestamps = requestTimestamps.computeIfAbsent(bucketKey, k -> new ArrayDeque<>());

        synchronized (timestamps) {
            // Loại bỏ các mốc thời gian đã quá cửa sổ trượt (mặc định 1 phút gần nhất)
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() >= windowMs) {
                timestamps.pollFirst();
            }

            if (timestamps.size() >= maxRequests) {
                throw new AppException(ErrorCode.TOO_MANY_REQUESTS);
            }

            timestamps.addLast(now);
        }
    }

    /**
     * Dọn dẹp các bucket đã hết hạn trên RAM định kỳ mỗi 5 phút (300_000 ms) để tránh phình bộ nhớ.
     */
    @Scheduled(fixedRate = 300_000)
    public void cleanupExpiredBuckets() {
        long now = System.currentTimeMillis();
        long windowMs = Math.max(windowSeconds, 1L) * 1000L;
        int removed = 0;

        for (Map.Entry<String, Deque<Long>> entry : requestTimestamps.entrySet()) {
            Deque<Long> timestamps = entry.getValue();
            boolean shouldRemove;
            synchronized (timestamps) {
                while (!timestamps.isEmpty() && now - timestamps.peekFirst() >= windowMs) {
                    timestamps.pollFirst();
                }
                shouldRemove = timestamps.isEmpty();
            }
            if (shouldRemove && requestTimestamps.remove(entry.getKey(), timestamps)) {
                removed++;
            }
        }

        if (removed > 0) {
            log.debug("RateLimiterService đã dọn {} bucket hết hạn trên RAM", removed);
        }
    }
}
