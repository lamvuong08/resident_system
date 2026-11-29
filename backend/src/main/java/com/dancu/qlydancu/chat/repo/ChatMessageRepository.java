package com.dancu.qlydancu.chat.repo;

import com.dancu.qlydancu.chat.model.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @Query("SELECT m FROM ChatMessage m WHERE m.conversation.id = :cid ORDER BY m.id DESC")
    List<ChatMessage> findLatest(@Param("cid") Long conversationId, Pageable pageable);

    @Modifying
    @Query("DELETE FROM ChatMessage m WHERE m.conversation.id = :cid")
    int deleteAllByConversation(@Param("cid") Long conversationId);
}
