package com.dancu.qlydancu.chat.admin;

import java.time.LocalDate;

/** Một căn hộ còn khoản chưa thanh toán trong kỳ. ownerName/phone chỉ dùng khi tạo file, không đưa cho LLM. */
public record UnpaidRow(String apartmentCode, String buildingCode, int floor, long unpaidAmount,
                        long pendingAmount, int unpaidItems, LocalDate earliestDue, boolean overdue,
                        String ownerName, String phone) {
}
