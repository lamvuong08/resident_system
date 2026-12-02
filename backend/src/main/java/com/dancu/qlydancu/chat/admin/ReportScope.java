package com.dancu.qlydancu.chat.admin;

/**
 * Phạm vi báo cáo đã được backend xác thực với DB (id có thật). Tầng luôn đi kèm tòa.
 */
public record ReportScope(Type type, Long buildingId, String buildingCode, Integer floor,
                          Long apartmentId, String apartmentCode) {

    public enum Type { ALL, BUILDING, FLOOR, APARTMENT }

    public String label() {
        return switch (type) {
            case ALL -> "toàn chung cư";
            case BUILDING -> "tòa " + buildingCode;
            case FLOOR -> "tòa " + buildingCode + ", tầng " + floor;
            case APARTMENT -> "căn hộ " + apartmentCode;
        };
    }

    /** Hậu tố tên file, chỉ gồm ký tự an toàn. */
    public String fileTag() {
        return switch (type) {
            case ALL -> "toan-chung-cu";
            case BUILDING -> buildingCode;
            case FLOOR -> buildingCode + "-tang-" + floor;
            case APARTMENT -> apartmentCode;
        };
    }
}
