package com.dancu.qlydancu.chat.admin;

import java.util.List;

/** issuedApartments = số căn có hóa đơn đã phát hành trong kỳ (mẫu số cho "N/M căn"). */
public record UnpaidReport(String periodKey, ReportScope scope, int issuedApartments, List<UnpaidRow> rows) {

    public String periodLabel() {
        return periodKey.substring(5) + "/" + periodKey.substring(0, 4);
    }

    public long totalUnpaid() {
        return rows.stream().mapToLong(UnpaidRow::unpaidAmount).sum();
    }

    public int overdueCount() {
        return (int) rows.stream().filter(UnpaidRow::overdue).count();
    }
}
