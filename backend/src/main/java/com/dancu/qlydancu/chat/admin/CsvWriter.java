package com.dancu.qlydancu.chat.admin;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** CSV UTF-8 có BOM (Excel đọc đúng tiếng Việt), dấu phẩy, CRLF. Chống công thức: ô chữ bắt đầu bằng = @ + - sẽ thêm dấu ' phía trước. */
public final class CsvWriter {

    private CsvWriter() {
    }

    public static byte[] write(List<String> header, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder("﻿");
        appendLine(sb, header.stream().map(h -> (Object) h).toList());
        for (List<Object> r : rows) {
            appendLine(sb, r);
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendLine(StringBuilder sb, List<Object> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(cell(cells.get(i)));
        }
        sb.append("\r\n");
    }

    static String cell(Object v) {
        if (v == null) return "";
        if (v instanceof Number n) return Long.toString(n.longValue());
        String s = v.toString();
        if (!s.isEmpty()) {
            char c = s.charAt(0);
            boolean formula = c == '=' || c == '@' || c == '\t' || c == '\r'
                    || ((c == '+' || c == '-') && !(s.length() > 1 && Character.isDigit(s.charAt(1))));
            if (formula) s = "'" + s;
        }
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
