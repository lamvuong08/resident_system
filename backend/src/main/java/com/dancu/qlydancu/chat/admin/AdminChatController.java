package com.dancu.qlydancu.chat.admin;

import com.dancu.qlydancu.chat.admin.AdminChatDtos.ExportRequest;
import com.dancu.qlydancu.chat.admin.AdminChatDtos.Request;
import com.dancu.qlydancu.chat.admin.AdminChatDtos.Response;
import com.dancu.qlydancu.chat.service.ChatHistoryService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** /api/admin/chat/** — quyền ROLE_ADMIN đã được SecurityConfig áp cho /api/admin/**. */
@RestController
@RequestMapping("/api/admin/chat")
public class AdminChatController {

    private final AdminChatService service;

    public AdminChatController(AdminChatService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Response> chat(@Valid @RequestBody Request request, Authentication auth) {
        return ResponseEntity.ok(service.reply(auth.getName(), request.message()));
    }

    /** Admin đã bấm nút đồng ý: tạo và tải file ngay, không lưu trên server. */
    @PostMapping("/export")
    public ResponseEntity<byte[]> export(@Valid @RequestBody ExportRequest request, Authentication auth) {
        UnpaidReportFile.Built file = service.export(auth.getName(), request.token(), request.format());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.bytes());
    }

    @GetMapping("/history")
    public ResponseEntity<List<ChatHistoryService.Item>> history(@RequestParam(defaultValue = "50") int limit,
                                                                 Authentication auth) {
        return ResponseEntity.ok(service.history(auth.getName(), limit));
    }

    @DeleteMapping("/history")
    public ResponseEntity<Void> clear(Authentication auth) {
        service.clearHistory(auth.getName());
        return ResponseEntity.noContent().build();
    }
}
