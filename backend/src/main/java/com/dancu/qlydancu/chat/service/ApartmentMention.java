package com.dancu.qlydancu.chat.service;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tìm mã căn hộ được nhắc trong một đoạn chữ. Mã dạng "A1-0101" (tòa + tầng 2 số + phòng 2 số).
 * Chấp nhận viết thường, thiếu dấu gạch, có khoảng trắng, hoặc thiếu số 0 đầu ("a1 101").
 * Chỉ trả ứng viên; việc mã đó có tồn tại thật hay không do tầng gọi kiểm tra với DB.
 */
public final class ApartmentMention {

    private static final Pattern CODE =
            Pattern.compile("(?<![A-Za-z0-9])([A-Za-z]\\d{1,2})\\s*[-\u2013]?\\s*(\\d{3,4})(?!\\d)");
    private static final int MAX_CANDIDATES = 8;

    private ApartmentMention() {
    }

    public static Set<String> extractCodes(String text) {
        Set<String> out = new LinkedHashSet<>();
        if (text == null) {
            return out;
        }
        Matcher m = CODE.matcher(text);
        while (m.find() && out.size() < MAX_CANDIDATES) {
            out.add(normalize(m.group(1), m.group(2)));
        }
        return out;
    }

    /** Chuẩn hóa mã đã lưu (ví dụ "A1-0101") về cùng dạng với extractCodes. */
    public static String normalizeOwn(String code) {
        Set<String> c = extractCodes(code);
        return c.isEmpty() ? (code == null ? "" : code.trim().toUpperCase(Locale.ROOT)) : c.iterator().next();
    }

    private static String normalize(String building, String room) {
        String r = room.length() == 3 ? "0" + room : room;
        return building.toUpperCase(Locale.ROOT) + "-" + r;
    }
}
