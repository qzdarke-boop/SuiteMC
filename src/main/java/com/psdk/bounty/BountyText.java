package com.psdk.bounty;

/** Textos legacy isolados para evitar chamadas diretas à Adventure no Paper 26.2. */
final class BountyText {
    private BountyText() {}

    static final String RESET = "§r";
    static final String WHITE = "§f";
    static final String GRAY = "§7";

    static String hex(String value) {
        String h = value == null ? "FFFFFF" : value.replace("#", "").replace("&", "");
        if (h.length() != 6) return WHITE;
        StringBuilder out = new StringBuilder("§x");
        for (char c : h.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            out.append('§').append(c);
        }
        return out.toString();
    }

    static String color(String hex, String text) {
        return RESET + hex(hex) + (text == null ? "" : text);
    }
}
