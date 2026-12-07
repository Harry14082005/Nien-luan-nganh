package com.nhom8.nien_luan_nganh.service.ai;

import java.util.HashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.nhom8.nien_luan_nganh.config.UserDetailsImpl;
import com.nhom8.nien_luan_nganh.enums.AiUsageStatus;
import com.nhom8.nien_luan_nganh.exception.AppException;
import com.nhom8.nien_luan_nganh.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.JsonNode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class GroqAiServiceImpl implements AiService {
    private final RestClient aiRestClient;
    private final ObjectMapper objectMapper;
    private final AiQuotaService aiQuotaService;

    @Value("${ai.groq.api-key:}")
    private String apiKey;

    @Value("${ai.groq.model:openai/gpt-oss-20b}")
    private String model;

    // Model chuyên dùng cho dịch thuật (mặc định dùng chung ai.groq.model nếu chưa
    // cấu hình riêng)
    @Value("${ai.groq.translation-model:${ai.groq.model:openai/gpt-oss-20b}}")
    private String translationModel;

    @Value("${ai.groq.url:https://api.groq.com/openai/v1/chat/completions}")
    private String apiUrl;

    @Value("${ai.groq.max-tokens:3000}")
    private int maxTokens;

    // Sinh văn bản (cho dịch)
    @Override
    public String generateText(String prompt) {
        // Mặc định temperature 0.2: rất chính xác, cực kỳ phù hợp cho Dịch thuật
        return generate(prompt, 0.2, false, translationModel, maxTokens, "TRANSLATION");
    }

    @Override
    public String generateText(String prompt, double temperature) {
        return generate(prompt, temperature, false, translationModel, maxTokens, "GENERAL");
    }

    @Override
    // Sinh JSON (cho lịch hẹn và poll)
    public String generateJson(String prompt) {
        // Temperature 0.1 và bật response_format json_object
        return generate(prompt, 0.1, true, model, maxTokens, "SUGGESTION");
    }

    @Override
    // Sinh JSON chuyên cho dịch thuật bằng model nhẹ (llama-3.1-8b-instant) để tăng
    // tốc & tiết kiệm quota
    public String generateTranslationJson(String prompt) {
        return generate(prompt, 0.1, true, translationModel, maxTokens, "TRANSLATION");
    }

    @Override
    // Kiểm tra AI có khả dụng hay hông
    public boolean isAvailable() {
        return apiKey != null && !apiKey.isBlank() && !apiKey.contains("your_groq_api_key");
    }

    // Hàm nội bộ gửi HTTP Request tới Groq theo chuẩn OpenAI Chat Completion
    private String generate(String prompt, double temperature, boolean jsonMode, String targetModel, int tokenLimit, String feature) {
        // kiểm tra key có đúng chưa trước khi gửi
        if (!isAvailable()) {
            log.warn("Chưa cấu hình Groq API Key trong application.properties!");
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        UUID currentUserId = resolveCurrentUserId();
        aiQuotaService.checkQuotaBeforeCall(currentUserId, feature, targetModel);

        Map<String, Object> userMessage = Map.of("role", "user", "content", prompt);

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", targetModel);
        requestBody.put("messages", List.of(userMessage));
        requestBody.put("temperature", temperature);
        requestBody.put("max_tokens", tokenLimit);

        // Bật chế độ ép trả về JSON nếu cần bóc tách dữ liệu
        if (jsonMode) {
            requestBody.put("response_format", Map.of("type", "json_object"));
        }
        int maxAttempts = 2;
        Exception lastException = null;
        long startTime = System.currentTimeMillis();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                log.info("========== [GROQ AI REQUEST] (Lần thử {}) ==========", attempt);
                log.info("Model: {}, Temperature: {}, JSON mode: {}", targetModel, temperature, jsonMode);
                log.debug("Prompt:\n{}", prompt);

                // gửi http post
                String responseBody = aiRestClient.post()
                        .uri(apiUrl)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody) // biến cái Map<String, Object> thành Json
                        .retrieve()
                        .body(String.class);

                log.info("========== [GROQ AI RESPONSE RAW] (Lần thử {}) ==========\n{}", attempt, responseBody);

                long latencyMs = System.currentTimeMillis() - startTime;
                JsonNode root = objectMapper.readTree(responseBody);
                JsonNode usage = root.path("usage");
                int promptTokens = usage.path("prompt_tokens").asInt(0);
                int completionTokens = usage.path("completion_tokens").asInt(0);
                int totalTokens = usage.path("total_tokens").asInt(promptTokens + completionTokens);

                JsonNode choices = root.path("choices");
                if (choices.isArray() && !choices.isEmpty()) {
                    aiQuotaService.recordUsageSafe(currentUserId, feature, targetModel, AiUsageStatus.SUCCESS,
                            promptTokens, completionTokens, totalTokens, latencyMs, null);
                    String content = choices.get(0).path("message").path("content").asText();
                    return content != null ? content.trim() : "";
                }
                aiQuotaService.recordUsageSafe(currentUserId, feature, targetModel, AiUsageStatus.FAILED,
                        promptTokens, completionTokens, totalTokens, latencyMs, "EMPTY_CHOICES");
                log.warn("Groq không trả về choices hợp lệ: {}", responseBody);
                return "";
            } catch (Exception e) {
                lastException = e;
                log.warn("Lỗi khi gọi Groq AI (lần thử {}/{}): {}", attempt, maxAttempts, e.getMessage());
                if (attempt < maxAttempts) {
                    try {
                        Thread.sleep(600); // Tạm dừng ngắn 600ms trước khi thử lại lần 2
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }

        long latencyMs = System.currentTimeMillis() - startTime;
        String errCode = lastException != null ? lastException.getClass().getSimpleName() : "UNKNOWN_ERROR";
        aiQuotaService.recordUsageSafe(currentUserId, feature, targetModel, AiUsageStatus.FAILED,
                0, 0, 0, latencyMs, errCode);

        if (lastException != null) {
            lastException.printStackTrace();
            log.error("Tất cả {} lần gọi Groq AI đều thất bại: {}", maxAttempts, lastException.getMessage(), lastException);
        }
        throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
    }

    private UUID resolveCurrentUserId() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserDetailsImpl userDetails) {
                return userDetails.getUser().getUserId();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
