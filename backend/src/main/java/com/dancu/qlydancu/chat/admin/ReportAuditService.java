package com.dancu.qlydancu.chat.admin;

import com.dancu.qlydancu.chat.model.ChatReportAudit;
import com.dancu.qlydancu.chat.repo.ChatReportAuditRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Ghi nhật ký báo cáo; lỗi ghi nhật ký không được làm hỏng câu trả lời. */
@Service
public class ReportAuditService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReportAuditService.class);
    public static final String UNPAID = "UNPAID_APARTMENTS";

    private final ChatReportAuditRepository repo;

    public ReportAuditService(ChatReportAuditRepository repo) {
        this.repo = repo;
    }

    public void record(Long userId, String periodKey, ReportScope scope, Integer rowCount, String formats, String status) {
        try {
            String params = "{\"period\":\"" + periodKey + "\",\"scope\":\"" + scope.type() + "\"}";
            repo.save(new ChatReportAudit(userId, scope.buildingId(), scope.apartmentId(), UNPAID,
                    scope.type().name(), scope.floor(), periodKey, params, rowCount, formats, status));
        } catch (RuntimeException ex) {
            LOGGER.warn("Could not write chat_report_audit: {}", ex.getMessage());
        }
    }
}
