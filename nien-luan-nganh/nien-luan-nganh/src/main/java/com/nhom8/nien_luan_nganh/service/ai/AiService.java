package com.nhom8.nien_luan_nganh.service.ai;

public interface AiService {
    public record DetectTranslateResult(String source, String translation) {
    }

    // Sinh văn bản (cho dịch)
    String generateText(String prompt);

    String generateText(String prompt, double temperature);

    // Sinh JSON (cho lịch hẹn và poll)
    String generateJson(String prompt);

    // Sinh JSON bằng model nhẹ/nhanh chuyên dùng cho dịch thuật tần suất cao
    default String generateTranslationJson(String prompt) {
        return generateJson(prompt);
    }

    // Kiểm tra AI có khả dụng hay hông
    boolean isAvailable();
}
