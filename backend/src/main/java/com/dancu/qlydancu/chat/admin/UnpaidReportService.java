package com.dancu.qlydancu.chat.admin;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Báo cáo "căn hộ chưa thanh toán theo tháng". Mọi tham số được xác thực với DB trước khi truy vấn;
 * LLM không bao giờ viết SQL hay chọn id. Hóa đơn nháp (chưa phát hành) bị loại.
 */
@Service
public class UnpaidReportService {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final String ISSUED = "(b.legacy_issued = TRUE OR b.issued_at IS NOT NULL OR b.status = 'PAID')";

    private final NamedParameterJdbcTemplate jdbc;

    public UnpaidReportService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Chấp nhận "YYYY-MM" hoặc "MM/YYYY"; trả về dạng chuẩn "YYYY-MM". */
    public static String parsePeriod(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ReportInputException("Bạn muốn xem hóa đơn của tháng nào? (ví dụ: tháng 11/2026)");
        }
        String s = raw.trim();
        try {
            YearMonth ym = s.contains("/")
                    ? YearMonth.parse(s, java.time.format.DateTimeFormatter.ofPattern("M/uuuu"))
                    : YearMonth.parse(s);
            if (ym.getYear() < 2000 || ym.getYear() > 2100) {
                throw new ReportInputException("Tháng bạn nêu không hợp lệ. Vui lòng nhập lại, ví dụ 11/2026.");
            }
            return ym.toString();
        } catch (DateTimeParseException ex) {
            throw new ReportInputException("Tháng bạn nêu không hợp lệ. Vui lòng nhập lại, ví dụ 11/2026.");
        }
    }

    @Transactional(readOnly = true)
    public ReportScope resolveScope(String scopeType, String buildingCode, Integer floor, String apartmentCode) {
        String type = scopeType == null ? "ALL" : scopeType.trim().toUpperCase(Locale.ROOT);
        return switch (type) {
            case "ALL" -> new ReportScope(ReportScope.Type.ALL, null, null, null, null, null);
            case "BUILDING" -> {
                Map<String, Object> b = findBuilding(buildingCode);
                yield new ReportScope(ReportScope.Type.BUILDING, id(b), code(b), null, null, null);
            }
            case "FLOOR" -> {
                Map<String, Object> b = findBuilding(buildingCode);
                if (floor == null) {
                    throw new ReportInputException("Bạn muốn xem tầng mấy của tòa " + code(b) + "?");
                }
                Object total = b.get("total_floors");
                if (floor < 1 || (total instanceof Number n && floor > n.intValue())) {
                    throw new ReportInputException("Tòa " + code(b) + " không có tầng " + floor + ".");
                }
                yield new ReportScope(ReportScope.Type.FLOOR, id(b), code(b), floor, null, null);
            }
            case "APARTMENT" -> {
                if (apartmentCode == null || apartmentCode.isBlank()) {
                    throw new ReportInputException("Bạn muốn xem căn hộ nào? (ví dụ: A1-0101)");
                }
                String c = apartmentCode.trim().toUpperCase(Locale.ROOT);
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT a.id, a.code, a.building_id, bd.code AS bcode FROM apartments a "
                                + "JOIN buildings bd ON bd.id = a.building_id WHERE UPPER(a.code) = :c",
                        Map.of("c", c));
                if (rows.isEmpty()) {
                    throw new ReportInputException("Không tìm thấy căn hộ " + c + ".");
                }
                Map<String, Object> r = rows.get(0);
                yield new ReportScope(ReportScope.Type.APARTMENT, ((Number) r.get("building_id")).longValue(),
                        String.valueOf(r.get("bcode")), null, id(r), String.valueOf(r.get("code")));
            }
            default -> throw new ReportInputException("Phạm vi báo cáo chưa được hỗ trợ.");
        };
    }

    private Map<String, Object> findBuilding(String buildingCode) {
        if (buildingCode == null || buildingCode.isBlank()) {
            throw new ReportInputException("Bạn muốn xem tòa nào? (A1, A2 hoặc B1)");
        }
        String c = buildingCode.trim().toUpperCase(Locale.ROOT);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, code, total_floors FROM buildings WHERE UPPER(code) = :c", Map.of("c", c));
        if (rows.isEmpty()) {
            throw new ReportInputException("Không tìm thấy tòa " + c + ".");
        }
        return rows.get(0);
    }

    private static Long id(Map<String, Object> m) {
        return ((Number) m.get("id")).longValue();
    }

    private static String code(Map<String, Object> m) {
        return String.valueOf(m.get("code"));
    }

    @Transactional(readOnly = true)
    public UnpaidReport build(String periodKey, ReportScope scope) {
        MapSqlParameterSource p = new MapSqlParameterSource("period", periodKey);
        String where = switch (scope.type()) {
            case ALL -> "";
            case BUILDING -> " AND a.building_id = :bid";
            case FLOOR -> " AND a.building_id = :bid AND a.floor_number = :floor";
            case APARTMENT -> " AND a.id = :aid";
        };
        if (scope.buildingId() != null) p.addValue("bid", scope.buildingId());
        if (scope.floor() != null) p.addValue("floor", scope.floor());
        if (scope.apartmentId() != null) p.addValue("aid", scope.apartmentId());

        Integer issued = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT a.id) FROM bills b JOIN apartments a ON a.id = b.apartment_id "
                        + "WHERE b.period_key = :period AND " + ISSUED + where, p, Integer.class);

        String owner = "(SELECT r.%s FROM households h JOIN residents r ON r.household_id = h.id "
                + "WHERE h.apartment_id = a.id ORDER BY (r.relationship = 'HEAD') DESC, r.id LIMIT 1)";
        String sql = "SELECT a.code AS acode, bd.code AS bcode, a.floor_number AS fl, "
                + "SUM(CASE WHEN d.status = 'UNPAID' THEN d.amount ELSE 0 END) AS unpaid, "
                + "SUM(CASE WHEN d.status = 'PENDING' THEN d.amount ELSE 0 END) AS pending, "
                + "SUM(CASE WHEN d.status = 'UNPAID' THEN 1 ELSE 0 END) AS items, "
                + "MIN(CASE WHEN d.status = 'UNPAID' THEN d.due_date END) AS due, "
                + owner.formatted("full_name") + " AS owner_name, "
                + owner.formatted("phone") + " AS phone "
                + "FROM bill_details d JOIN bills b ON b.id = d.bill_id "
                + "JOIN apartments a ON a.id = b.apartment_id JOIN buildings bd ON bd.id = a.building_id "
                + "WHERE b.period_key = :period AND " + ISSUED + where
                + " GROUP BY a.id, a.code, bd.code, a.floor_number "
                + "HAVING SUM(CASE WHEN d.status = 'UNPAID' THEN d.amount ELSE 0 END) > 0 "
                + "ORDER BY bd.code, a.floor_number, a.code";

        LocalDateTime now = LocalDateTime.now(VN);
        List<UnpaidRow> rows = jdbc.query(sql, p, (rs, i) -> {
            Timestamp due = rs.getTimestamp("due");
            LocalDate dueDate = due == null ? null : due.toLocalDateTime().toLocalDate();
            boolean overdue = due != null && due.toLocalDateTime().isBefore(now);
            return new UnpaidRow(rs.getString("acode"), rs.getString("bcode"), rs.getInt("fl"),
                    rs.getLong("unpaid"), rs.getLong("pending"), rs.getInt("items"), dueDate, overdue,
                    rs.getString("owner_name"), rs.getString("phone"));
        });
        return new UnpaidReport(periodKey, scope, issued == null ? 0 : issued, rows);
    }
}
