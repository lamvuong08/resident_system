package com.dancu.qlydancu.chat.admin;

/** Tham số báo cáo không hợp lệ; message là câu tiếng Việt hiển thị thẳng cho admin. */
public class ReportInputException extends RuntimeException {
    public ReportInputException(String message) {
        super(message);
    }
}
