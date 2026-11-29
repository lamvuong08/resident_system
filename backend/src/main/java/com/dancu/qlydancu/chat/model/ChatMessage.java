package com.dancu.qlydancu.chat.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Một lượt hỏi hoặc đáp. status/model/latency phục vụ kiểm tra chất lượng và lỗi của LLM. */
@Entity
@Table(name = "chat_messages", indexes = @Index(name = "idx_chat_msg_conv", columnList = "conversation_id, id"))
public class ChatMessage {

    public enum Role { USER, ASSISTANT }

    /** OK: trả lời bình thường; GUARD_REJECTED: bị chốt chặn số liệu chặn; EMPTY: LLM không trả nội dung; SCOPE_DENIED: câu hỏi nhắc căn hộ khác nên bị từ chối trước khi gọi LLM; ERROR: gọi LLM lỗi. */
    public enum Status { OK, GUARD_REJECTED, SCOPE_DENIED, EMPTY, ERROR }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ChatConversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "model", length = 80)
    private String model;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected ChatMessage() {
    }

    public ChatMessage(ChatConversation conversation, Role role, String content, Status status, String model, Long latencyMs) {
        this.conversation = conversation;
        this.role = role;
        this.content = content;
        this.status = status;
        this.model = model;
        this.latencyMs = latencyMs;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public ChatConversation getConversation() { return conversation; }
    public Role getRole() { return role; }
    public String getContent() { return content; }
    public Status getStatus() { return status; }
    public String getModel() { return model; }
    public Long getLatencyMs() { return latencyMs; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
