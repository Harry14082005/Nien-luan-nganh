package com.nhom8.nien_luan_nganh.config;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Aspect tự động ghi log giám sát Request/Response cho toàn bộ REST Controller.
 * Thu thập siêu dữ liệu (Method, URI, IP, User, Thời gian thực thi),
 * phát hiện API chạy chậm và đảm bảo an toàn tuyệt đối (không log mật khẩu/token nhạy cảm).
 */
@Aspect
@Component
@Slf4j
public class LoggingAspect {

    private static final long SLOW_THRESHOLD_MS = 1000L; // Cảnh báo nếu API xử lý trên 1000ms (1 giây)

    /**
     * Bắt tất cả các class hoặc phương thức nằm trong Controller hoặc được đánh dấu @RestController.
     */
    @Pointcut("within(@org.springframework.web.bind.annotation.RestController *) || within(com.nhom8.nien_luan_nganh.controller..*)")
    public void controllerPointcut() {
    }

    @Around("controllerPointcut()")
    public Object logAroundController(ProceedingJoinPoint joinPoint) throws Throwable {
        HttpServletRequest request = getCurrentHttpRequest();

        // Phan nay sẽ không joinPoint.getArgs() -> tránh lộ mật khẩu, jwtToken hoặc dữ liệu nhạy cảm
        String httpMethod = request != null ? request.getMethod() : "N/A";
        String requestUri = request != null ? request.getRequestURI() : "N/A";
        String clientIp = request != null ? getClientIp(request) : "N/A";
        String currentUser = getCurrentUsername();
        String className = joinPoint.getSignature().getDeclaringType().getSimpleName();
        String methodName = joinPoint.getSignature().getName();

        // 1. Log khi bắt đầu xử lý request
        log.info("[HTTP IN]  {} {} | User: {} | IP: {} | Handler: {}.{}()",
                httpMethod, requestUri, currentUser, clientIp, className, methodName);

        long startTime = System.currentTimeMillis();
        try {
            // 2. Thực thi phương thức Controller
            Object result = joinPoint.proceed(); 
            long duration = System.currentTimeMillis() - startTime;

            // 3. Log khi xử lý thành công kèm thời gian chạy
            if (duration > SLOW_THRESHOLD_MS) {
                log.warn("[HTTP SLOW] {} {} | User: {} | Time: {}ms (VƯỢT NGƯỠNG {}ms)",
                        httpMethod, requestUri, currentUser, duration, SLOW_THRESHOLD_MS);
            } else {
                log.info("[HTTP OUT] {} {} | User: {} | Time: {}ms | Status: 200 OK",
                        httpMethod, requestUri, currentUser, duration);
            }

            return result;
        } catch (Throwable ex) {
            long duration = System.currentTimeMillis() - startTime;
            // 4. Log khi xảy ra ngoại lệ (để GlobalExceptionHandler tiếp tục chuẩn hóa mã lỗi trả về client)
            log.error("[HTTP ERR] {} {} | User: {} | Time: {}ms | Exception: {} - {}",
                    httpMethod, requestUri, currentUser, duration, ex.getClass().getSimpleName(), ex.getMessage());
            throw ex;
        }
    }

    // lấy thông tin cấp độ 
    private HttpServletRequest getCurrentHttpRequest() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            return attributes != null ? attributes.getRequest() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String getCurrentUsername() {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.isAuthenticated()
                    && !"anonymousUser".equals(authentication.getPrincipal())) {
                return authentication.getName();
            }
        } catch (Exception ignored) {
        }
        return "Anonymous";
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip != null ? ip : "Unknown";
    }
}
