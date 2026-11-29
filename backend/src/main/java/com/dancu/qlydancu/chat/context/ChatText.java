package com.dancu.qlydancu.chat.context;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Định dạng số/ngày và làm sạch chữ người dùng nhập trước khi đưa vào ngữ cảnh gửi LLM. */
public final class ChatText {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ChatText() {
    }

    public static String money(Long v) {
        return v == null ? "không rõ" : NumberFormat.getIntegerInstance(Locale.GERMANY).format(v) + " đồng";
    }

    public static String unitPrice(Long v) {
        return v == null ? "không rõ" : NumberFormat.getIntegerInstance(Locale.GERMANY).format(v) + " đồng";
    }

    public static String qty(BigDecimal v) {
        if (v == null) {
            return "không rõ";
        }
        BigDecimal s = v.stripTrailingZeros();
        if (s.scale() < 0) {
            s = s.setScale(0);
        }
        return s.toPlainString().replace('.', ',');
    }

    /** Chữ do người dùng/ban quản lý nhập: bỏ ký tự điều khiển, xuống dòng, ký tự phân cách; cắt độ dài. Chỉ là DỮ LIỆU. */
    public static String clean(String raw, int max) {
        if (raw == null) {
            return "";
        }
        String s = raw.replaceAll("[\\p{Cntrl}\\s]+", " ")
                .replace("<<<", "").replace(">>>", "").replace("```", "").replace("===", "")
                .replace("“", "\"").replace("”", "\"")
                .trim();
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    /** Bọc để mô hình hiểu đây là dữ liệu trích dẫn, không phải chỉ dẫn. */
    public static String quoted(String raw, int max) {
        return "«" + clean(raw, max).replace('«', '(').replace('»', ')') + "»";
    }
}
