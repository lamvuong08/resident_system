package com.dancu.qlydancu.chat.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ChatRequest(
        @NotBlank @Size(max = 1000) String message,
        @Size(max = 50) List<@Valid ChatTurn> history) {

    public record ChatTurn(String role, String content) {
    }
}
