package com.dancu.qlydancu.chat.service;

import com.dancu.qlydancu.chat.config.GeminiProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Gọi REST generateContent của Gemini. API key chỉ đi trong header, không bao giờ vào log hay phản hồi. */
@Service
public class GeminiClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(GeminiClient.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    /** role là "user" hoặc "model" theo chuẩn Gemini. */
    public record Turn(String role, String text) {
    }

    private final RestClient restClient;
    private final GeminiProperties props;

    public GeminiClient(@Qualifier("geminiRestClient") RestClient restClient, GeminiProperties props) {
        this.restClient = restClient;
        this.props = props;
    }

    public String generate(String systemPrompt, List<Turn> turns) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))));
        }
        body.put("contents", turns.stream()
                .map(t -> Map.of("role", t.role(), "parts", List.of(Map.of("text", t.text()))))
                .toList());
        body.put("generationConfig", Map.of(
                "maxOutputTokens", props.maxOutputTokens(),
                "temperature", props.temperature()));

        // Đọc phản hồi dạng chuỗi rồi tự parse JSON: không phụ thuộc vào header Content-Type
        // (có môi trường/proxy trả application/octet-stream làm Spring không chọn được bộ đọc JSON).
        String raw;
        try {
            raw = restClient.post()
                    .uri("/models/{model}:generateContent", normalizedModel())
                    .header("x-goog-api-key", props.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException ex) {
            throw mapHttpError(ex);
        } catch (ResourceAccessException ex) {
            LOGGER.warn("Gemini request failed: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "Trợ lý phản hồi quá lâu. Vui lòng thử lại.");
        } catch (RestClientException ex) {
            LOGGER.warn("Gemini response could not be read: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Trợ lý đang gặp sự cố. Vui lòng thử lại sau.");
        }
        JsonNode response;
        try {
            response = (raw == null || raw.isBlank()) ? null : JSON.readTree(raw);
        } catch (JsonProcessingException ex) {
            LOGGER.warn("Gemini returned non-JSON body (first 300 chars): {}",
                    raw.length() > 300 ? raw.substring(0, 300) : raw);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Trợ lý đang gặp sự cố. Vui lòng thử lại sau.");
        }
        return extractText(response);
    }

    private String normalizedModel() {
        String model = props.model().trim();
        return model.startsWith("models/") ? model.substring("models/".length()) : model;
    }

    private ResponseStatusException mapHttpError(RestClientResponseException ex) {
        int status = ex.getStatusCode().value();
        String detail = ex.getResponseBodyAsString();
        if (detail.length() > 500) {
            detail = detail.substring(0, 500);
        }
        LOGGER.warn("Gemini returned HTTP {}: {}", status, detail);

        if (status == 429) {
            return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Trợ lý đang quá tải hoặc đã hết lượt miễn phí. Vui lòng thử lại sau ít phút.");
        }
        if (status >= 400 && status < 500) {
            // 400/401/403/404: thường do key sai, model sai hoặc khu vực chưa hỗ trợ; chi tiết nằm trong log.
            return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Trợ lý chưa sẵn sàng. Vui lòng liên hệ ban quản lý.");
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Trợ lý đang gặp sự cố. Vui lòng thử lại sau.");
    }

    private String extractText(JsonNode response) {
        if (response == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        JsonNode parts = response.path("candidates").path(0).path("content").path("parts");
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                if (part.path("thought").asBoolean(false)) {
                    continue;
                }
                text.append(part.path("text").asText(""));
            }
        }
        String result = text.toString().trim();
        if (result.isEmpty()) {
            LOGGER.warn("Gemini returned no text (finishReason={}, blockReason={})",
                    response.path("candidates").path(0).path("finishReason").asText("?"),
                    response.path("promptFeedback").path("blockReason").asText("none"));
        }
        return result;
    }
}
