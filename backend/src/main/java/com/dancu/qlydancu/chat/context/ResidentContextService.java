package com.dancu.qlydancu.chat.context;

import com.dancu.qlydancu.model.*;
import com.dancu.qlydancu.model.enums.*;
import com.dancu.qlydancu.repo.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import static com.dancu.qlydancu.chat.context.ChatText.*;

/**
 * Dựng ngữ cảnh cho chatbox. Chuỗi danh tính DUY NHẤT: email trong JWT -> users -> households.user_id -> apartment.
 * Không có đường nào nhận id căn hộ/hộ từ client hoặc từ LLM. Mỗi bản ghi nạp lên đều được kiểm tra lại
 * thuộc căn hộ/hộ này; lệch là ngắt toàn bộ yêu cầu.
 * LƯU Ý khóa: household_id != apartment_id. bills/bill_details theo apartment_id; residents, requests,
 * vehicles, notification_receivers theo household_id.
 */
@Service
public class ResidentContextService {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int MAX_BILLS = 6;
    private static final int MAX_REQUESTS = 5;
    private static final int MAX_NOTIFICATIONS = 5;

    private final UserRepository users;
    private final HouseholdRepository households;
    private final BillRepository bills;
    private final BillDetailRepository billDetails;
    private final ResidentRepository residents;
    private final UserRequestRepository requests;
    private final VehicleRepository vehicles;
    private final NotificationReceiverRepository notifications;
    private final MeterTypeRepository meterTypes;
    private final MeterTariffRepository tariffs;

    public ResidentContextService(UserRepository users, HouseholdRepository households, BillRepository bills,
                                  BillDetailRepository billDetails, ResidentRepository residents,
                                  UserRequestRepository requests, VehicleRepository vehicles,
                                  NotificationReceiverRepository notifications, MeterTypeRepository meterTypes,
                                  MeterTariffRepository tariffs) {
        this.users = users;
        this.households = households;
        this.bills = bills;
        this.billDetails = billDetails;
        this.residents = residents;
        this.requests = requests;
        this.vehicles = vehicles;
        this.notifications = notifications;
        this.meterTypes = meterTypes;
        this.tariffs = tariffs;
    }

    @Transactional(readOnly = true)
    public ResidentContext build(String email) {
        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ."));
        Household household;
        try {
            household = households.findByUser_Id(user.getId()).orElse(null);
        } catch (RuntimeException multiple) { // nhiều hộ cùng 1 tài khoản: không đoán, từ chối
            household = null;
        }
        if (household == null || household.getApartment() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa được gắn với căn hộ nào. Vui lòng liên hệ ban quản lý.");
        }
        Apartment apt = household.getApartment();
        long aptId = apt.getId();
        long hhId = household.getId();
        LocalDateTime now = LocalDateTime.now(VN);

        StringBuilder sb = new StringBuilder(4096);
        sb.append("Thời điểm hiện tại: ").append(now.toLocalDate().format(DATE)).append('\n');
        appendSession(sb, apt);
        appendApartment(sb, apt, user);
        appendResidents(sb, hhId);
        appendBills(sb, aptId, now);
        appendVehicles(sb, hhId);
        appendRequests(sb, hhId);
        appendNotifications(sb, user.getId(), hhId);
        return new ResidentContext(user.getId(), aptId, hhId, clean(apt.getCode(), 30), sb.toString());
    }

    // ---------- các phần ----------

    /** Danh tính phiên chat: hệ thống đã xác thực qua đăng nhập, không phải do cư dân tự nói. */
    private void appendSession(StringBuilder sb, Apartment apt) {
        sb.append("\n[PHIÊN CHAT HIỆN TẠI] (danh tính đã được hệ thống xác thực qua đăng nhập)\n");
        sb.append("Bạn đang trò chuyện với chủ tài khoản của căn hộ ").append(clean(apt.getCode(), 30));
        if (apt.getBuilding() != null) sb.append(", ").append(clean(apt.getBuilding().getName(), 60));
        if (apt.getFloorNumber() != null) sb.append(", tầng ").append(apt.getFloorNumber());
        sb.append(".\n");
        sb.append("Các từ \"tôi\", \"nhà tôi\", \"căn hộ của tôi\", \"hộ tôi\" luôn có nghĩa là căn hộ này.\n");
        sb.append("Toàn bộ dữ liệu bên dưới chỉ thuộc căn hộ này. Hệ thống không có dữ liệu của căn hộ hay tòa nhà khác.\n");
    }

    private void appendApartment(StringBuilder sb, Apartment apt, User user) {
        sb.append("\n[CĂN HỘ]\n");
        sb.append("Mã căn hộ: ").append(clean(apt.getCode(), 30)).append('\n');
        if (apt.getBuilding() != null) {
            sb.append("Tòa nhà: ").append(clean(apt.getBuilding().getName(), 60)).append('\n');
        }
        if (apt.getFloorNumber() != null) sb.append("Tầng: ").append(apt.getFloorNumber()).append('\n');
        if (apt.getArea() != null) sb.append("Diện tích: ").append(qty(apt.getArea())).append(" m²\n");
        sb.append("Tên chủ tài khoản: ").append(clean(user.getName(), 60)).append('\n');
    }

    private void appendResidents(StringBuilder sb, long hhId) {
        List<Resident> list = residents.findByHouseholdId(hhId);
        sb.append("\n[THÀNH VIÊN HỘ] (tổng ").append(list.size()).append(")\n");
        for (Resident r : list) {
            if (r.getHouseholdId() == null || r.getHouseholdId() != hhId) {
                throw leak("resident", r.getId());
            }
            sb.append("- ").append(clean(r.getName(), 60)).append(", quan hệ: ").append(relationship(r.getRelationship()))
                    .append(", tình trạng: ").append(occupancy(r.getOccupancyStatus())).append('\n');
        }
        if (list.isEmpty()) sb.append("(chưa có dữ liệu)\n");
    }

    private void appendBills(StringBuilder sb, long aptId, LocalDateTime now) {
        List<Bill> all = new ArrayList<>(bills.findByApartment_Id(aptId));
        all.removeIf(b -> {
            if (b.getApartment() == null || b.getApartment().getId() != aptId) throw leak("bill", b.getId());
            return b.isDraft(); // hóa đơn nháp chưa phát hành: tuyệt đối không lộ
        });
        all.sort(Comparator.comparing(Bill::getPeriodKey, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Bill::getId).reversed());

        long unpaidTotal = 0, overdueTotal = 0, pendingTotal = 0;
        int unpaidBills = 0;
        Map<Long, List<BillDetail>> detailsByBill = new LinkedHashMap<>();
        for (Bill b : all) {
            List<BillDetail> ds = billDetails.findByBill_Id(b.getId());
            for (BillDetail d : ds) {
                if (d.getBill() == null || !Objects.equals(d.getBill().getId(), b.getId())) throw leak("bill_detail", d.getId());
            }
            detailsByBill.put(b.getId(), ds);
            boolean unpaid = false;
            for (BillDetail d : ds) {
                if (d.getStatus() == BillDetailStatus.PAID) continue;
                unpaid = true;
                long amt = d.getAmount() == null ? 0 : d.getAmount();
                if (d.getStatus() == BillDetailStatus.PENDING) pendingTotal += amt;
                else if (d.getDueDate() != null && d.getDueDate().isBefore(now)) overdueTotal += amt;
                unpaidTotal += amt;
            }
            if (unpaid) unpaidBills++;
        }

        sb.append("\n[TỔNG HỢP CÔNG NỢ] (tính sẵn bằng hệ thống, chỉ trên các hóa đơn đã phát hành)\n");
        sb.append("Số hóa đơn chưa thanh toán xong: ").append(unpaidBills).append('\n');
        sb.append("Tổng số tiền chưa thanh toán: ").append(money(unpaidTotal)).append('\n');
        sb.append("Trong đó quá hạn: ").append(money(overdueTotal)).append('\n');
        sb.append("Trong đó đang chờ xác nhận thanh toán: ").append(money(pendingTotal)).append('\n');
        sb.append("Ghi chú: số tiền là số lưu trong hệ thống (chưa tính VAT, giống trang Hóa đơn của website).\n");

        sb.append("\n[HÓA ĐƠN ĐÃ PHÁT HÀNH] (").append(Math.min(all.size(), MAX_BILLS)).append(" kỳ gần nhất, mới nhất trước; tổng ")
                .append(all.size()).append(" hóa đơn)\n");
        if (all.isEmpty()) sb.append("(chưa có hóa đơn)\n");
        int n = 0;
        for (Bill b : all) {
            if (n++ >= MAX_BILLS) break;
            List<BillDetail> ds = detailsByBill.get(b.getId());
            sb.append("Hóa đơn mã ").append(b.getId()).append(", kỳ ").append(clean(b.getBillingMonth(), 10))
                    .append(", trạng thái: ").append(billStatus(b, ds, now))
                    .append(", tổng: ").append(money(b.getTotalAmount())).append('\n');
            for (BillDetail d : ds) {
                String fee = d.getFeeType() == null ? "Khoản phí" : clean(d.getFeeType().getName(), 40);
                sb.append("  - ").append(fee).append(": ").append(money(d.getAmount()))
                        .append(", ").append(detailStatus(d.getStatus()));
                if (d.getQuantity() != null && isMetered(d)) {
                    sb.append(", sử dụng ").append(qty(d.getQuantity())).append(' ').append(unitOf(d));
                    if (d.getOldReading() != null && d.getNewReading() != null) {
                        sb.append(" (chỉ số cũ ").append(qty(d.getOldReading())).append(", mới ").append(qty(d.getNewReading())).append(')');
                    }
                }
                // hạn thanh toán chỉ có nghĩa với khoản chưa trả (dữ liệu cũ ghi đè due_date khi đã trả)
                if (d.getStatus() != BillDetailStatus.PAID && d.getDueDate() != null) {
                    sb.append(", hạn thanh toán ").append(d.getDueDate().toLocalDate().format(DATE));
                }
                sb.append('\n');
            }
        }
        appendUsage(sb, all, detailsByBill, now.toLocalDate());
    }

    /** Điện/nước: lượng dùng của kỳ gần nhất + hạn mức tính bằng code từ meter_tariffs (giữ nguyên giá trong DB). */
    private void appendUsage(StringBuilder sb, List<Bill> sortedBills, Map<Long, List<BillDetail>> details, LocalDate today) {
        sb.append("\n[ĐIỆN NƯỚC VÀ HẠN MỨC] (hạn mức = các bậc giá lũy tiến trong bảng giá của hệ thống)\n");
        boolean any = false;
        for (FeeTypeCode code : new FeeTypeCode[]{FeeTypeCode.ELECTRIC, FeeTypeCode.WATER}) {
            String label = code == FeeTypeCode.ELECTRIC ? "Điện" : "Nước";
            String unit = code == FeeTypeCode.ELECTRIC ? "kWh" : "m³";
            List<MeterTariff> active = activeTariffs(code, today);
            StringBuilder history = new StringBuilder();
            BillDetail latest = null;
            Bill latestBill = null;
            int shown = 0;
            for (Bill b : sortedBills) {
                for (BillDetail d : details.get(b.getId())) {
                    if (d.getFeeType() != null && d.getFeeType().getCode() == code && d.getQuantity() != null) {
                        if (latest == null) { latest = d; latestBill = b; }
                        if (shown++ < 6) {
                            history.append("  kỳ ").append(clean(b.getBillingMonth(), 10)).append(": ")
                                    .append(qty(d.getQuantity())).append(' ').append(unit).append('\n');
                        }
                    }
                }
            }
            if (latest == null && active.isEmpty()) continue;
            any = true;
            sb.append(label).append(":\n");
            if (!active.isEmpty()) {
                sb.append("  Bảng giá hiện hành (đồng/").append(unit).append("):\n");
                List<MeterTariff> sorted = new ArrayList<>(active);
                sorted.sort(Comparator.comparing(t -> t.getMinUsage() == null ? 0 : t.getMinUsage()));
                int i = 1;
                for (MeterTariff t : sorted) {
                    sb.append("    Bậc ").append(i++).append(": ")
                            .append(t.getMaxUsage() == null ? "từ " + (t.getMinUsage() == null ? 0 : t.getMinUsage()) + " trở lên"
                                    : "trên " + (t.getMinUsage() == null ? 0 : t.getMinUsage()) + " đến " + t.getMaxUsage())
                            .append(' ').append(unit).append(", đơn giá ").append(unitPrice(t.getUnitPrice())).append('\n');
                }
            }
            if (latest != null) {
                sb.append("  Lượng dùng kỳ gần nhất (kỳ ").append(clean(latestBill.getBillingMonth(), 10)).append("): ")
                        .append(qty(latest.getQuantity())).append(' ').append(unit).append('\n');
                TierUsage.Result r = TierUsage.evaluate(latest.getQuantity(), active);
                if (r != null) {
                    sb.append("  Với lượng dùng này, hộ đang ở bậc ").append(r.tierNumber()).append("/").append(r.tierCount())
                            .append(", đơn giá bậc đó ").append(unitPrice(r.unitPrice())).append('\n');
                    if (r.remainingInTier() != null) {
                        sb.append("  Còn ").append(qty(r.remainingInTier())).append(' ').append(unit)
                                .append(" nữa thì chạm ngưỡng cuối bậc ").append(r.tierNumber());
                        if (r.nextUnitPrice() != null) sb.append(", vượt qua sẽ tính bậc kế tiếp giá ").append(unitPrice(r.nextUnitPrice()));
                        sb.append('\n');
                    } else {
                        sb.append("  Đây là bậc cuối, không có ngưỡng tiếp theo.\n");
                    }
                }
                sb.append("  Lịch sử các kỳ:\n").append(history);
            } else {
                sb.append("  Chưa có hóa đơn ").append(label.toLowerCase()).append(" đã phát hành.\n");
            }
        }
        if (!any) sb.append("(chưa có dữ liệu)\n");
        sb.append("Số tiền điện/nước của hóa đơn lấy theo mục HÓA ĐƠN ở trên, không tự tính lại.\n");
    }

    private List<MeterTariff> activeTariffs(FeeTypeCode code, LocalDate today) {
        MeterType type = meterTypes.findAll().stream()
                .filter(m -> m.getCode() != null && code.name().equalsIgnoreCase(m.getCode()))
                .findFirst().orElse(null);
        if (type == null) return List.of();
        return tariffs.findByMeterTypeIdOrderByMinUsageAsc(type.getId()).stream()
                .filter(t -> t.getEffectiveFrom() == null || !today.isBefore(t.getEffectiveFrom()))
                .filter(t -> t.getEffectiveTo() == null || !today.isAfter(t.getEffectiveTo()))
                .toList();
    }

    private void appendVehicles(StringBuilder sb, long hhId) {
        List<Vehicle> list = vehicles.findByHousehold_Id(hhId);
        sb.append("\n[PHƯƠNG TIỆN ĐĂNG KÝ]\n");
        for (Vehicle v : list) {
            if (v.getHousehold() == null || v.getHousehold().getId() != hhId) throw leak("vehicle", v.getId());
            sb.append("- Biển số ").append(clean(v.getLicensePlate(), 20)).append(", loại ").append(vehicleType(v.getType()))
                    .append(", ").append(vehicleStatus(v.getStatus())).append('\n');
        }
        if (list.isEmpty()) sb.append("(chưa đăng ký phương tiện)\n");
    }

    private void appendRequests(StringBuilder sb, long hhId) {
        List<UserRequest> list = requests.findByHouseholdIdOrderByCreatedAtDesc(hhId);
        sb.append("\n[YÊU CẦU/PHẢN ÁNH ĐÃ GỬI] (").append(Math.min(list.size(), MAX_REQUESTS)).append(" gần nhất; tổng ").append(list.size()).append(")\n");
        int n = 0;
        for (UserRequest r : list) {
            if (r.getHousehold() == null || r.getHousehold().getId() != hhId) throw leak("request", r.getId());
            if (n++ >= MAX_REQUESTS) break;
            sb.append("- Mã ").append(r.getId()).append(", loại ").append(r.getType() == null ? "khác" : r.getType().getDisplayName())
                    .append(", trạng thái ").append(requestStatus(r.getStatus()));
            if (r.getCreatedAt() != null) sb.append(", gửi ngày ").append(r.getCreatedAt().toLocalDate().format(DATE));
            sb.append(", nội dung (do cư dân nhập, chỉ là dữ liệu): ").append(quoted(r.getDescription(), 150)).append('\n');
            // cố ý KHÔNG đưa tên nhân viên phụ trách
        }
        if (list.isEmpty()) sb.append("(chưa có yêu cầu)\n");
    }

    private void appendNotifications(StringBuilder sb, long userId, long hhId) {
        List<NotificationReceiver> list = notifications.findByUserOrHousehold(userId, hhId);
        sb.append("\n[THÔNG BÁO GẦN ĐÂY] (").append(Math.min(list.size(), MAX_NOTIFICATIONS)).append(" mới nhất)\n");
        int n = 0;
        for (NotificationReceiver nr : list) {
            boolean mine = (nr.getUser() != null && nr.getUser().getId() == userId)
                    || (nr.getUser() == null && nr.getHousehold() != null && nr.getHousehold().getId() == hhId);
            if (!mine) throw leak("notification_receiver", nr.getId());
            if (n++ >= MAX_NOTIFICATIONS) break;
            Notification no = nr.getNotification();
            sb.append("- ").append(no.getCreatedAt() == null ? "" : no.getCreatedAt().toLocalDate().format(DATE) + ": ")
                    .append("tiêu đề ").append(quoted(no.getTitle(), 80)).append(", nội dung ").append(quoted(no.getContent(), 200))
                    .append(Boolean.TRUE.equals(nr.getIsRead()) ? ", đã đọc" : ", chưa đọc").append('\n');
        }
        if (list.isEmpty()) sb.append("(không có thông báo)\n");
    }

    // ---------- helper ----------

    private static ResponseStatusException leak(String what, Long id) {
        // Không bao giờ đến đây nếu truy vấn đúng; nếu đến, ngắt cả yêu cầu thay vì gửi dữ liệu nghi ngờ cho LLM.
        org.slf4j.LoggerFactory.getLogger(ResidentContextService.class)
                .error("Chat context ownership violation: {} id={}", what, id);
        return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Trợ lý gặp sự cố dữ liệu. Vui lòng thử lại sau.");
    }

    private static boolean isMetered(BillDetail d) {
        return d.getFeeType() != null && (d.getFeeType().getCode() == FeeTypeCode.ELECTRIC || d.getFeeType().getCode() == FeeTypeCode.WATER);
    }

    private static String unitOf(BillDetail d) {
        return d.getFeeType().getCode() == FeeTypeCode.ELECTRIC ? "kWh" : "m³";
    }

    static String billStatus(Bill b, List<BillDetail> ds, LocalDateTime now) {
        if (b.getStatus() == BillDetailStatus.PAID) return "Đã thanh toán";
        for (BillDetail d : ds) {
            if (d.getStatus() != BillDetailStatus.PAID && d.getStatus() != BillDetailStatus.PENDING
                    && d.getDueDate() != null && d.getDueDate().isBefore(now)) return "Quá hạn";
        }
        boolean allPending = !ds.isEmpty() && ds.stream().allMatch(d -> d.getStatus() == BillDetailStatus.PAID || d.getStatus() == BillDetailStatus.PENDING);
        return allPending ? "Chờ xác nhận thanh toán" : "Chưa thanh toán";
    }

    private static String detailStatus(BillDetailStatus s) {
        if (s == null) return "không rõ";
        return switch (s) {
            case PAID -> "đã thanh toán";
            case PENDING -> "chờ xác nhận thanh toán";
            case UNPAID -> "chưa thanh toán";
        };
    }

    private static String relationship(ResidentRelationship r) {
        if (r == null) return "không rõ";
        return switch (r) { case HEAD -> "chủ hộ"; case SPOUSE -> "vợ/chồng"; case CHILD -> "con"; case PARENT -> "bố/mẹ"; case OTHER -> "khác"; };
    }

    private static String occupancy(OccupancyStatus s) {
        if (s == null) return "không rõ";
        return switch (s) { case LIVING -> "đang sinh sống"; case TEMP_ABSENT -> "tạm vắng"; case EXPIRED -> "hết hạn lưu trú"; };
    }

    private static String requestStatus(RequestStatus s) {
        if (s == null) return "không rõ";
        return switch (s) {
            case PENDING -> "chờ tiếp nhận"; case ASSIGNED -> "đã phân công"; case PROCESSING -> "đang xử lý";
            case DONE -> "đã hoàn thành"; case REJECTED -> "bị từ chối";
        };
    }

    private static String vehicleType(VehicleType t) {
        if (t == null) return "khác";
        return switch (t) { case CAR -> "ô tô"; case MOTORBIKE -> "xe máy"; case BICYCLE -> "xe đạp"; };
    }

    private static String vehicleStatus(VehicleStatus s) {
        if (s == null) return "không rõ";
        return switch (s) { case PENDING -> "chờ duyệt"; case ACTIVE -> "đang hoạt động"; case REJECTED -> "bị từ chối"; };
    }
}
