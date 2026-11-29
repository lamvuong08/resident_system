package com.dancu.qlydancu.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Cấu hình gọi Gemini API cho chatbox. apiKey và model đến từ GEMINI_API_KEY / GEMINI_MODEL
 * (đặt trong backend-local.properties hoặc biến môi trường), các giá trị còn lại có mặc định.
 */
@ConfigurationProperties("app.gemini")
public record GeminiProperties(
        String apiKey,
        String model,
        @DefaultValue("https://generativelanguage.googleapis.com/v1beta") String baseUrl,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("30s") Duration readTimeout,
        @DefaultValue("2048") int maxOutputTokens,
        @DefaultValue("10") int maxHistory,
        @DefaultValue("1000") int maxMessageChars,
        @DefaultValue("10") int rateLimitPerMinute,
        @DefaultValue("12") int globalRateLimitPerMinute,
        @DefaultValue("0.2") double temperature
) {
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank() && model != null && !model.isBlank();
    }
}
