package com.dancu.qlydancu.chat.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Mỗi tài khoản có đúng một cuộc hội thoại với trợ lý (cư dân: gắn hộ; admin: household_id NULL). */
@Entity
@Table(name = "chat_conversations",
        uniqueConstraints = @UniqueConstraint(name = "uk_chat_conv_user", columnNames = "user_id"))
public class ChatConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** NULL với hội thoại của admin (không gắn với căn hộ nào). */
    @Column(name = "household_id")
    private Long householdId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ChatConversation() {
    }

    public ChatConversation(Long userId, Long householdId) {
        this.userId = userId;
        this.householdId = householdId;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getHouseholdId() { return householdId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void touch() { this.updatedAt = LocalDateTime.now(); }
}
