package com.dancu.qlydancu.chat.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Nhật ký báo cáo của chatbox admin. Chỉ lưu tham số và số lượng, không lưu dữ liệu cư dân. */
@Entity
@Table(name = "chat_report_audit")
public class ChatReportAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "conversation_id")
    private Long conversationId;

    @Column(name = "building_id")
    private Long buildingId;

    @Column(name = "apartment_id")
    private Long apartmentId;

    @Column(name = "report_type", nullable = false, length = 40)
    private String reportType;

    @Column(name = "scope_type", nullable = false, length = 20)
    private String scopeType;

    @Column(name = "floor_number")
    private Integer floorNumber;

    @Column(name = "period_key", length = 7)
    private String periodKey;

    @Column(name = "params_json", columnDefinition = "TEXT")
    private String paramsJson;

    @Column(name = "row_count")
    private Integer rowCount;

    @Column(name = "output_formats", length = 40)
    private String outputFormats;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected ChatReportAudit() {
    }

    public ChatReportAudit(Long userId, Long buildingId, Long apartmentId, String reportType, String scopeType,
                           Integer floorNumber, String periodKey, String paramsJson, Integer rowCount,
                           String outputFormats, String status) {
        this.userId = userId;
        this.buildingId = buildingId;
        this.apartmentId = apartmentId;
        this.reportType = reportType;
        this.scopeType = scopeType;
        this.floorNumber = floorNumber;
        this.periodKey = periodKey;
        this.paramsJson = paramsJson;
        this.rowCount = rowCount;
        this.outputFormats = outputFormats;
        this.status = status;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
}
