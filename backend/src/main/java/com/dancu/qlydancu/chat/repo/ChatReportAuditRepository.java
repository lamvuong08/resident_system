package com.dancu.qlydancu.chat.repo;

import com.dancu.qlydancu.chat.model.ChatReportAudit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatReportAuditRepository extends JpaRepository<ChatReportAudit, Long> {
}
