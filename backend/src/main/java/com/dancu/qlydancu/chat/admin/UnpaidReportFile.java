package com.dancu.qlydancu.chat.admin;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Dựng nội dung file (Excel/CSV) từ báo cáo. Tên và SĐT chỉ xuất hiện ở đây, không bao giờ gửi cho LLM. */
public final class UnpaidReportFile {

    public record Built(byte[] bytes, String contentType, String filename) {
    }

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> HEADER = List.of("STT", "Tòa", "Tầng", "Căn hộ", "Chủ hộ", "Số điện thoại",
            "Số khoản chưa thanh toán", "Chưa thanh toán (VNĐ)", "Chờ xác nhận (VNĐ)", "Hạn thanh toán gần nhất", "Quá hạn");

    private UnpaidReportFile() {
    }

    public static Built build(UnpaidReport report, String format) {
        List<List<Object>> rows = new ArrayList<>();
        int i = 1;
        long totalUnpaid = 0;
        long totalPending = 0;
        for (UnpaidRow r : report.rows()) {
            rows.add(List.of(i++, r.buildingCode(), r.floor(), r.apartmentCode(), nz(r.ownerName()), nz(r.phone()),
                    r.unpaidItems(), r.unpaidAmount(), r.pendingAmount(),
                    r.earliestDue() == null ? "" : r.earliestDue().format(DMY), r.overdue() ? "Có" : "Không"));
            totalUnpaid += r.unpaidAmount();
            totalPending += r.pendingAmount();
        }
        rows.add(List.of("", "", "", "TỔNG (" + report.rows().size() + " căn)", "", "", "", totalUnpaid, totalPending, "", ""));

        String base = "chua-thanh-toan_" + report.periodKey() + "_" + report.scope().fileTag().replaceAll("[^A-Za-z0-9._-]", "-");
        if ("CSV".equals(format)) {
            return new Built(CsvWriter.write(HEADER, rows), "text/csv; charset=UTF-8", base + ".csv");
        }
        return new Built(XlsxWriter.write("Chưa thanh toán " + report.periodLabel().replace('/', '-'), HEADER, rows),
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", base + ".xlsx");
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
