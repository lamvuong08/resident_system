package com.dancu.qlydancu.chat.context;

/** Khối dữ liệu của ĐÚNG một căn hộ, dựng lại cho mỗi yêu cầu. apartmentCode dùng để đối chiếu phạm vi hỏi. */
public record ResidentContext(long userId, long apartmentId, long householdId, String apartmentCode, String text) {
}
