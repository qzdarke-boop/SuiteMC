package com.rede.wins.proxy.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class ColorUtil {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private ColorUtil() {}

    public static Component color(String text) {
        if (text == null) return Component.empty();
        return LEGACY.deserialize(text);
    }

    public static String legacy(String text) {
        return text == null ? "" : text.replace('&', '§');
    }
}
