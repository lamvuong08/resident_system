package com.dancu.qlydancu.chat.service;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chốt chặn đầu ra: mọi con số (từ 3 chữ số trở lên) trong câu trả lời phải xuất hiện trong ngữ cảnh căn hộ
 * hoặc trong chính câu hỏi của cư dân; nếu không thì bỏ câu trả lời. Đồng thời bỏ định dạng markdown.
 * Số 1-2 chữ số (bậc, tháng, ngày, số lượng nhỏ) được bỏ qua vì quá phổ biến trong lời văn.
 */
public final class ChatOutputGuard {

    private static final Pattern NUMBER = Pattern.compile("\\d[\\d.,]*");

    private ChatOutputGuard() {
    }

    /** @return câu trả lời đã làm sạch, hoặc null nếu có số lạ (nghi bịa/nhầm dữ liệu). */
    public static String check(String reply, String contextText, String userText) {
        if (reply == null || reply.isBlank()) {
            return null;
        }
        Set<String> allowed = numbers(contextText);
        allowed.addAll(numbers(userText));
        for (String n : numbers(reply)) {
            if (n.length() >= 3 && !allowed.contains(n)) {
                return null;
            }
        }
        return stripMarkdown(reply);
    }

    static Set<String> numbers(String text) {
        Set<String> out = new HashSet<>();
        if (text == null) {
            return out;
        }
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            String digits = m.group().replaceAll("\\D", "");
            if (!digits.isEmpty()) {
                out.add(digits);
            }
        }
        return out;
    }

    static String stripMarkdown(String s) {
        return s.replaceAll("(?m)^\\s*#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*[*+]\\s+", "- ")
                .replace("**", "").replace("__", "").replace("`", "")
                .replaceAll("\\*(\\S[^*\\n]*)\\*", "$1")
                .trim();
    }
}
