package com.dancu.qlydancu.chat.controller;

import com.dancu.qlydancu.chat.dto.ChatRequest;
import com.dancu.qlydancu.chat.dto.ChatResponse;
import com.dancu.qlydancu.chat.service.ChatService;
import jakarta.validation.Valid;
import com.dancu.qlydancu.chat.service.ChatHistoryService;
import org.springframework.http.ResponseEntity;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** POST /api/user/chat. Quyền ROLE_USER khai báo trong SecurityConfig. Danh tính LUÔN lấy từ token, không từ body. */
@RestController
@RequestMapping("/api/user/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request, Authentication authentication) {
        return ResponseEntity.ok(new ChatResponse(
                chatService.reply(authentication.getName(), request.message(), request.history())));
    }

    /** Lịch sử của chính tài khoản đăng nhập (cũ -> mới). */
    @GetMapping("/history")
    public ResponseEntity<List<ChatHistoryService.Item>> history(
            @RequestParam(defaultValue = "50") int limit, Authentication authentication) {
        return ResponseEntity.ok(chatService.history(authentication.getName(), limit));
    }

    @DeleteMapping("/history")
    public ResponseEntity<Void> clearHistory(Authentication authentication) {
        chatService.clearHistory(authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
