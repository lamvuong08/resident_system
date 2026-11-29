-- Bảng phục vụ chatbox/LLM (cư dân và admin).
-- Hibernate (ddl-auto=update) cũng có thể tự tạo; file này để chạy tay hoặc đưa vào quanlycudan.sql.

CREATE TABLE IF NOT EXISTS `chat_conversations` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `household_id` bigint DEFAULT NULL,             -- NULL với tài khoản admin (không thuộc hộ nào)
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chat_conv_user` (`user_id`),
  KEY `idx_chat_conv_household` (`household_id`),
  CONSTRAINT `fk_chat_conv_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_chat_conv_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `chat_messages` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `conversation_id` bigint NOT NULL,
  `role` varchar(16) NOT NULL,          -- USER | ASSISTANT
  `content` text NOT NULL,
  `status` varchar(20) NOT NULL,        -- OK | GUARD_REJECTED | SCOPE_DENIED | EMPTY | ERROR
  `model` varchar(80) DEFAULT NULL,
  `latency_ms` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_chat_msg_conv` (`conversation_id`,`id`),
  CONSTRAINT `fk_chat_msg_conv` FOREIGN KEY (`conversation_id`) REFERENCES `chat_conversations` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Nhật ký báo cáo của chatbox admin (chỉ lưu tham số và số lượng, KHÔNG lưu nội dung dữ liệu cư dân).
CREATE TABLE IF NOT EXISTS `chat_report_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,               -- admin yêu cầu
  `conversation_id` bigint DEFAULT NULL,
  `building_id` bigint DEFAULT NULL,       -- phạm vi: tòa nhà
  `apartment_id` bigint DEFAULT NULL,      -- phạm vi: căn hộ
  `report_type` varchar(40) NOT NULL,
  `scope_type` varchar(20) NOT NULL,       -- APARTMENT | FLOOR | BUILDING | ALL
  `floor_number` int DEFAULT NULL,         -- phạm vi: tầng (đi kèm building_id)
  `period_key` varchar(7) DEFAULT NULL,    -- kỳ hóa đơn YYYY-MM
  `params_json` text,
  `row_count` int DEFAULT NULL,
  `output_formats` varchar(40) DEFAULT NULL, -- ví dụ XLSX,CSV,PDF,CHART
  `status` varchar(20) NOT NULL,           -- OK | DENIED | ERROR
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_chat_audit_user` (`user_id`,`created_at`),
  CONSTRAINT `fk_chat_audit_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_chat_audit_conv` FOREIGN KEY (`conversation_id`) REFERENCES `chat_conversations` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_chat_audit_building` FOREIGN KEY (`building_id`) REFERENCES `buildings` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_chat_audit_apartment` FOREIGN KEY (`apartment_id`) REFERENCES `apartments` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Nếu bảng chat_conversations đã được tạo từ bản trước, chạy thêm:
-- ALTER TABLE chat_conversations MODIFY household_id bigint NULL;
-- ALTER TABLE chat_conversations DROP COLUMN scope;   -- chỉ nếu cột scope đã tồn tại
