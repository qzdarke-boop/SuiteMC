package com.rede.wins.paper.topboard;

import com.rede.wins.common.TopWinsEntry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class TopWinsFormat {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public static final String COLOR = "<#fcc850>";
    public static final String TITLE = "TOP WINS";

    private TopWinsFormat() {}

    public static Component buildRankLine(int position, TopWinsEntry entry) {
        String value = String.format("%,d", entry.wins).replace(",", ".");
        return Component.empty()
                .decoration(TextDecoration.ITALIC, false)
                .append(positionPart(position))
                .append(playerPart(entry))
                .append(MM.deserialize("<!italic><#cbd1d7>: " + value));
    }

    public static Component buildHologramRankLine(int position, TopWinsEntry entry) {
        return buildRankLine(position, entry).append(Component.newline());
    }

    public static Component buildEmptyLine(int position) {
        return positionPart(position).append(MM.deserialize("<!italic><reset><#848c94>Vago"));
    }

    public static Component buildHologramEmptyLine(int position) {
        return buildEmptyLine(position).append(Component.newline());
    }

    private static Component positionPart(int position) {
        if (position <= 3) {
            return MM.deserialize("<!italic><reset><#848c94><bold>" + position + "</bold><#848c94> - ");
        }
        return MM.deserialize("<!italic><reset><#848c94>" + position + " - ");
    }

    private static Component playerPart(TopWinsEntry entry) {
        return Component.empty()
                .color(NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false)
                .append(PlayerDisplayNames.displayName(entry.uuid(), entry.name));
    }
}
