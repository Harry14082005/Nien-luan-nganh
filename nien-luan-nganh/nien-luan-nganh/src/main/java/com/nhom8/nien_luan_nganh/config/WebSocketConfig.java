package com.nhom8.nien_luan_nganh.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.messaging.MessageDeliveryException;
import java.util.Map;
import java.util.UUID;

/**
 * Cấu hình WebSocket STOMP Message Broker cho hệ thống Chat Real-time.
 * Tích hợp xác thực danh tính người dùng qua JWT Token ở cả 2 bước:
 * 1. HTTP Handshake (/ws?token=...)
 * 2. STOMP CONNECT frame (Authorization: Bearer ...)
 * Bật Heartbeat ping/pong 15s để phát hiện rớt mạng đột ngột (Zombie
 * Connections).
 */
@Configuration
@EnableWebSocketMessageBroker
@Order(Ordered.HIGHEST_PRECEDENCE + 99)
@RequiredArgsConstructor
@Slf4j
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtService jwtService;
    private final UserDetailsServiceImpl userDetailsService;

    /**
     * Đăng ký endpoint kết nối WebSocket Handshake (/ws).
     * Cho phép kết nối từ Vue.js Frontend (CORS pattern "*").
     * Hỗ trợ cả SockJS fallback (/ws) và Native WebSocket thuần (/ws-raw).
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Endpoint chính hỗ trợ SockJS (dành cho thư viện SockJS client trên browser)
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .addInterceptors(new JwtHandshakeInterceptor())
                // Dành cho web browser. Nếu mạng user bị chặn Websocket (tường lửa công ty, proxy cũ),
                // SockJS auto chuyển sang cơ chế giả lập như HTTP Streaming hoặc Long-Polling để không đứt mạng
                .withSockJS()
                .setHeartbeatTime(15000); // SockJS heartbeat ping định kỳ 15s

        // Endpoint WebSocket thuần riêng biệt (Postman, Mobile App, Native WS client)
        // Đặt /ws-raw để tránh xung đột HandlerMapping với endpoint /ws của SockJS
        // Danh cho Postman hoac App dt khong dung SockJS
        registry.addEndpoint("/ws-raw")
                .setAllowedOriginPatterns("*")
                .addInterceptors(new JwtHandshakeInterceptor());
    }

    /**
     * Cấu hình Message Broker định tuyến tin nhắn:
     * - /topic: Broadcast tin nhắn công cộng / phòng chat nhóm (ví dụ
     * /topic/room.{roomId}, /topic/users.presence)
     * - /queue: Gửi tin nhắn riêng / thông báo cá nhân (ví dụ
     * /user/queue/notifications)
     * - /app: Tiền tố các event do Client gửi lên Server, Spring chuyển tin nhắn
     * vào Controller có gắn @MessageMapping
     * - /user: Tiền tố định tuyến tin nhắn riêng cho từng User cụ thể (độc quyền)
     * - Heartbeat (15s/15s): Phát hiện Zombie Connections khi rớt mạng đột ngột
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {

        registry.enableSimpleBroker("/topic", "/queue")
                .setTaskScheduler(customHeartbeatTaskScheduler())
                .setHeartbeatValue(new long[] { 15000, 15000 }); // Ping/Pong mỗi 15 giây
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    /**
     * TaskScheduler chuyên dụng cho SimpleBroker để gửi và nhận ping-pong Heartbeat
     * theo định kỳ.
     */
    @Bean("customHeartbeatTaskScheduler")
    public TaskScheduler customHeartbeatTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler(); // wrapper cua spring -
                                                                           // ScheduledThreadPoolExecutor
        scheduler.setPoolSize(1); // 1 because: chi can gui 1 ky tu qua socket va doc lai 1 timestamp tren RAM xem
                                  // client co tra loi hong (khong query)
        scheduler.setThreadNamePrefix("ws-heartbeat-"); // dat tien to cho luong he thong
        scheduler.initialize();
        return scheduler;
    }

    /**
     * Cấu hình Interceptor chặn kênh Inbound để xác thực JWT Token khi nhận STOMP
     * CONNECT frame.
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            // chanel: connect, disconnect, send data
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                // Bat ngay luc Client gui CONNECT
                if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String token = null;

                    // 1. Lấy token từ Header STOMP (Authorization: Bearer <token>)
                    String authHeader = accessor.getFirstNativeHeader("Authorization");
                    if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
                        token = authHeader.substring(7);
                    } else if (StringUtils.hasText(accessor.getFirstNativeHeader("token"))) {
                        token = accessor.getFirstNativeHeader("token");
                    }

                    // 2. Nếu header không có, lấy token đã lưu trong Session Attributes từ bước
                    // Handshake (?token=...)
                    if (!StringUtils.hasText(token) && accessor.getSessionAttributes() != null) {
                        token = (String) accessor.getSessionAttributes().get("jwt_token");
                    }

                    // 3. Tiến hành giải mã và xác thực Token
                    if (StringUtils.hasText(token)) {
                        try {
                            if (!jwtService.isTokenExpired(token)) {
                                UUID userId = jwtService.extractUserId(token);
                                if (userId != null) {
                                    // loadUserById(), co token roi van can vi: (JWT la statless) Truong hop user
                                    // vua bi xoa tai khoan hay bi admin khoa 1 phut truoc, nhung token van con, he
                                    // thong van phai truy xuat db de xem trang thai (isAccountNonLocked,
                                    // isEnabled,..)
                                    UserDetails userDetails = userDetailsService.loadUserById(userId);
                                    if (jwtService.isTokenValid(token, userDetails)) {
                                        if (!userDetails.isAccountNonLocked()) {
                                            log.warn("Từ chối WebSocket do tài khoản bị khóa: userId = {}", userId);
                                            throw new MessageDeliveryException("USER_BANNED: Tài khoản đã bị khóa bởi quản trị viên");
                                        }
                                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                                userDetails,
                                                null,
                                                userDetails.getAuthorities());

                                        // Gán Principal vào phiên WebSocket STOMP
                                        // O bat ki dau trong controller, khi server dinh tuyen tinh nhan,... Spring deu
                                        // biet chinh xac no thuoc ve ai
                                        accessor.setUser(authentication);
                                        log.info("WebSocket kết nối thành công: userId = {}", userId);
                                    }
                                }
                            }
                        } catch (Exception e) {
                            log.error("Xác thực JWT WebSocket thất bại: {}", e.getMessage());
                        }
                    }

                    // 4. BẢO MẬT: Bắt buộc phải xác thực thành công, nếu không ngắt kết nối ngay
                    // lập tức!
                    if (accessor.getUser() == null) {
                        log.warn("Từ chối kết nối WebSocket: Chưa xác thực danh tính hoặc Token không hợp lệ");
                        throw new MessageDeliveryException("Unauthorized: Token không hợp lệ hoặc thiếu");
                    }
                } else if (accessor != null && (StompCommand.SEND.equals(accessor.getCommand()) || StompCommand.SUBSCRIBE.equals(accessor.getCommand()))) {
                    // Kiểm tra trên từng frame gửi dữ liệu hoặc đăng ký topic xem user có vừa bị admin khóa không
                    java.security.Principal principal = accessor.getUser();
                    if (principal instanceof UsernamePasswordAuthenticationToken auth) {
                        Object principalObj = auth.getPrincipal();
                        if (principalObj instanceof UserDetailsImpl userDetails) {
                            UUID userId = userDetails.getUserId();
                            if (userId != null) {
                                try {
                                    UserDetails latest = userDetailsService.loadUserById(userId);
                                    if (!latest.isAccountNonLocked()) {
                                        log.warn("Chặn thao tác WebSocket ({}) vì tài khoản userId = {} đã bị khóa", accessor.getCommand(), userId);
                                        throw new MessageDeliveryException("USER_BANNED: Tài khoản đã bị khóa bởi quản trị viên");
                                    }
                                } catch (MessageDeliveryException e) {
                                    throw e;
                                } catch (Exception ignored) {
                                }
                            }
                        }
                    }
                }
                return message;
            }
        });
    }

    /**
     * Interceptor xử lý giai đoạn HTTP Handshake:
     * Trích xuất tham số ?token=... từ URL và cất vào Session Attributes để STOMP
     * CONNECT frame tái sử dụng.
     */
    private static class JwtHandshakeInterceptor implements HandshakeInterceptor {

        @Override
        public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                WebSocketHandler wsHandler, Map<String, Object> attributes) {
            if (request instanceof ServletServerHttpRequest servletRequest) {
                String token = servletRequest.getServletRequest().getParameter("token");
                if (StringUtils.hasText(token)) {
                    attributes.put("jwt_token", token);
                }
            }
            return true;
        }

        @Override
        public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                WebSocketHandler wsHandler, Exception exception) {
            // Không cần xử lý sau bắt tay
        }
    }
}
