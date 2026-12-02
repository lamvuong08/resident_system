package com.dancu.qlydancu.chat.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AdminChatDtos {

    private AdminChatDtos() {
    }

    public record Request(@NotBlank @Size(max = 1000) String message) {
    }

    /** Nút gợi ý dưới câu trả lời: bấm = đồng ý tạo file định dạng format. */
    public record Action(String label, String format, String token, String filename) {
    }

    public record Response(String reply, List<Action> actions) {
    }

    public record ExportRequest(@NotBlank @Size(max = 100) String token, @NotBlank @Size(max = 10) String format) {
    }
}
