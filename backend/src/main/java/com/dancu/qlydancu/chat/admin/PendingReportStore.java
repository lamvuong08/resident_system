package com.dancu.qlydancu.chat.admin;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giữ TẠM (trong bộ nhớ, 30 phút) tham số của báo cáo đang chờ admin đồng ý xuất file.
 * Không lưu dữ liệu cư dân: khi xuất, báo cáo được truy vấn lại từ DB. Token gắn với đúng admin đã tạo.
 */
@Component
public class PendingReportStore {

    public record Pending(Long userId, String periodKey, ReportScope scope, Instant expiresAt) {
    }

    private static final long TTL_SECONDS = 30 * 60;
    private static final int MAX_ENTRIES = 500;

    private final ConcurrentHashMap<String, Pending> map = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public String put(Long userId, String periodKey, ReportScope scope) {
        Instant now = Instant.now();
        if (map.size() >= MAX_ENTRIES) {
            map.values().removeIf(p -> p.expiresAt().isBefore(now));
            if (map.size() >= MAX_ENTRIES) {
                map.clear();
            }
        }
        byte[] raw = new byte[18];
        random.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        map.put(token, new Pending(userId, periodKey, scope, now.plusSeconds(TTL_SECONDS)));
        return token;
    }

    public Pending get(String token, Long userId) {
        Pending p = token == null ? null : map.get(token);
        if (p == null || p.expiresAt().isBefore(Instant.now()) || !p.userId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Yêu cầu xuất file đã hết hạn. Vui lòng hỏi lại để tạo danh sách mới.");
        }
        return p;
    }
}
