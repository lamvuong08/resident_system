package com.dancu.qlydancu.chat.service;

import com.dancu.qlydancu.chat.config.GeminiProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Giới hạn theo từng người và toàn hệ thống (key miễn phí của Google có hạn mức chung cho mọi cư dân). */
@Component
public class ChatRateLimiter {

    private static final long WINDOW_MS = 60_000L;
    private final GeminiProperties props;
    private final Map<String, Deque<Long>> perUser = new ConcurrentHashMap<>();
    private final Deque<Long> global = new ArrayDeque<>();

    public ChatRateLimiter(GeminiProperties props) {
        this.props = props;
    }

    public void acquire(String userKey) {
        long now = System.currentTimeMillis();
        Deque<Long> mine = perUser.computeIfAbsent(userKey, k -> new ArrayDeque<>());
        synchronized (mine) {
            trim(mine, now);
            if (mine.size() >= props.rateLimitPerMinute()) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Bạn gửi hơi nhanh, vui lòng chờ vài giây rồi thử lại.");
            }
            synchronized (global) {
                trim(global, now);
                if (global.size() >= props.globalRateLimitPerMinute()) {
                    throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                            "Trợ lý đang có nhiều người hỏi cùng lúc. Vui lòng thử lại sau ít phút.");
                }
                global.addLast(now);
            }
            mine.addLast(now);
        }
        if (perUser.size() > 2000) {
            perUser.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    Long last = e.getValue().peekLast();
                    return last == null || last < now - WINDOW_MS;
                }
            });
        }
    }

    private static void trim(Deque<Long> q, long now) {
        while (!q.isEmpty() && q.peekFirst() < now - WINDOW_MS) {
            q.pollFirst();
        }
    }
}
