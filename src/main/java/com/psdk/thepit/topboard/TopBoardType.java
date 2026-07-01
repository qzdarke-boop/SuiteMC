package com.psdk.thepit.topboard;

public enum TopBoardType {
    KILLS("<#ff5555>", "TOP KILLS", "abates"),
    HOURS("<#55ffff>", "TOP HORAS", "horas"),
    COINS("<#fcc850>", "TOP COINS", "coins");

    private final String color;
    private final String title;
    private final String unit;

    TopBoardType(String color, String title, String unit) {
        this.color = color;
        this.title = title;
        this.unit = unit;
    }

    public String getColor() { return color; }
    public String getTitle() { return title; }
    public String getUnit() { return unit; }

    public static TopBoardType fromId(String id) {
        if (id == null) return null;
        return switch (id.toLowerCase()) {
            case "kills", "kill", "abates" -> KILLS;
            case "hours", "horas", "hora" -> HOURS;
            case "coins", "coin", "dinheiro" -> COINS;
            default -> null;
        };
    }

    public String getId() {
        return name().toLowerCase();
    }
}
