package com.dancu.qlydancu.chat.service;

import com.dancu.qlydancu.chat.model.ChatConversation;
import com.dancu.qlydancu.chat.model.ChatMessage;
import com.dancu.qlydancu.chat.repo.ChatConversationRepository;
import com.dancu.qlydancu.chat.repo.ChatMessageRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lịch sử chat lưu trong DB, khóa theo user_id lấy từ phiên đăng nhập (không bao giờ từ client).
 * Mỗi hàm nhận userId đã xác thực; không có hàm nào nhận conversationId từ bên ngoài.
 */
@Service
public class ChatHistoryService {

    public record Item(String role, String content, java.time.LocalDateTime createdAt) {
    }

    private final ChatConversationRepository conversations;
    private final ChatMessageRepository messages;

    public ChatHistoryService(ChatConversationRepository conversations, ChatMessageRepository messages) {
        this.conversations = conversations;
        this.messages = messages;
    }

    /** Các câu hỏi gần nhất của chính người dùng này (cũ -> mới), để làm ngữ cảnh. */
    @Transactional(readOnly = true)
    public List<String> recentQuestions(Long userId, int maxQuestions) {
        var conv = conversations.findByUserId(userId).orElse(null);
        if (conv == null) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (ChatMessage m : messages.findLatest(conv.getId(), PageRequest.of(0, Math.max(1, maxQuestions) * 4))) {
            if (m.getRole() == ChatMessage.Role.USER && out.size() < maxQuestions) {
                out.add(m.getContent());
            }
        }
        Collections.reverse(out);
        return out;
    }

    @Transactional
    public void saveExchange(Long userId, Long householdId, String question, String reply,
                             ChatMessage.Status status, String model, long latencyMs) {
        ChatConversation conv = conversations.findByUserId(userId)
                .orElseGet(() -> conversations.save(new ChatConversation(userId, householdId)));
        messages.save(new ChatMessage(conv, ChatMessage.Role.USER, question, ChatMessage.Status.OK, null, null));
        messages.save(new ChatMessage(conv, ChatMessage.Role.ASSISTANT, reply, status, model, latencyMs));
        conv.touch();
        conversations.save(conv);
    }

    @Transactional(readOnly = true)
    public List<Item> list(Long userId, int limit) {
        var conv = conversations.findByUserId(userId).orElse(null);
        if (conv == null) {
            return List.of();
        }
        List<Item> out = new ArrayList<>();
        for (ChatMessage m : messages.findLatest(conv.getId(), PageRequest.of(0, Math.min(Math.max(limit, 1), 200)))) {
            out.add(new Item(m.getRole() == ChatMessage.Role.USER ? "user" : "assistant", m.getContent(), m.getCreatedAt()));
        }
        Collections.reverse(out);
        return out;
    }

    @Transactional
    public void clear(Long userId) {
        conversations.findByUserId(userId).ifPresent(c -> messages.deleteAllByConversation(c.getId()));
    }
}
