package com.dancu.qlydancu.chat.repo;

import com.dancu.qlydancu.chat.model.ChatConversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, Long> {
    Optional<ChatConversation> findByUserId(Long userId);
}
