package com.dancu.qlydancu.chat.context;

import com.dancu.qlydancu.model.MeterTariff;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Tính "hạn mức" bằng code (không để LLM tự tính). Bậc k phủ khoảng (min, max]; max = null là bậc cuối.
 * Biểu giá lấy nguyên từ bảng meter_tariffs.
 */
public final class TierUsage {

    public record Result(int tierNumber, int tierCount, long unitPrice, Integer tierMax,
                         BigDecimal remainingInTier, Long nextUnitPrice) {
    }

    private TierUsage() {
    }

    public static Result evaluate(BigDecimal usage, List<MeterTariff> tariffs) {
        if (usage == null || usage.signum() < 0 || tariffs == null || tariffs.isEmpty()) {
            return null;
        }
        List<MeterTariff> tiers = tariffs.stream()
                .sorted(Comparator.comparing(t -> t.getMinUsage() == null ? 0 : t.getMinUsage()))
                .toList();
        for (int i = 0; i < tiers.size(); i++) {
            MeterTariff t = tiers.get(i);
            boolean last = t.getMaxUsage() == null;
            if (last || usage.compareTo(BigDecimal.valueOf(t.getMaxUsage())) <= 0) {
                BigDecimal remaining = last ? null : BigDecimal.valueOf(t.getMaxUsage()).subtract(usage);
                Long next = (i + 1 < tiers.size()) ? tiers.get(i + 1).getUnitPrice() : null;
                return new Result(i + 1, tiers.size(), t.getUnitPrice(), t.getMaxUsage(), remaining, next);
            }
        }
        return null; // biểu giá không phủ hết (không có bậc cuối): không tính, để LLM không đoán
    }
}
