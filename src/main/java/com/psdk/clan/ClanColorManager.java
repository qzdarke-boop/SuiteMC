package com.psdk.clan;

import org.bukkit.Material;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Adaptador de exibição das cores de clan para a GUI nova.
 *
 * Não substitui o sistema de cores existente ({@link ClanCommand} + {@link ColorManager}):
 * apenas expõe as cores sólidas/gradientes/animadas como {@link ClanColorEntry} no formato
 * que a {@link ClanGUI} consome (gradiente, permissão, material e displayName já prontos
 * para MiniMessage). A identidade de cada cor continua sendo o {@code hex} (mesmo valor
 * salvo em {@code clans.color}).
 */
public class ClanColorManager {

    /** Entrada de cor pronta para a GUI. {@code gradiente} = identidade salva no clan. */
    public record ClanColorEntry(String id, String displayName, String gradiente,
                                 String permissao, Material material) {}

    private final Map<String, ClanColorEntry> colors = new LinkedHashMap<>();

    public ClanColorManager() {
        reload();
    }

    public void reload() {
        colors.clear();
        addAll(ClanCommand.CLAN_COLORS, false);
        addAll(ClanCommand.CLAN_GRADIENTS, false);
        addAll(ClanCommand.CLAN_ANIMATED, true);
    }

    private void addAll(java.util.List<ClanCommand.ClanColor> list, boolean animated) {
        for (ClanCommand.ClanColor c : list) {
            Material mat;
            try { mat = Material.valueOf(c.material().toUpperCase()); }
            catch (IllegalArgumentException e) { mat = Material.WHITE_DYE; }

            String label = "Cor " + capitalize(c.name());

            String display;
            if (c.isGradient()) {
                display = c.hex() + label + "</gradient>";
            } else if (animated) {
                // Usa cor representativa derivada do nome; o hex real é sentinela do motor de animação.
                display = "<" + deriveAnimatedPreview(c.name()) + ">" + label;
            } else {
                display = "<" + c.hex() + ">" + label;
            }

            colors.put(c.name(), new ClanColorEntry(c.name(), display, c.hex(), c.permission(), mat));
        }
    }

    private static String deriveAnimatedPreview(String name) {
        String l = name.toLowerCase();
        if (l.contains("SILVER") || l.contains("SHIMMER"))             return "#C0C0C0";
        if (l.contains("GRAY") || l.contains("GREY"))                  return "#808080";
        if (l.contains("SHADOW") || l.contains("YING YANG")
                || l.contains("YINYANG") || l.contains("VAMPIRE")
                || l.contains("MIDNIGHT") || l.contains("NIGHT SKY")
                || l.contains("DEVILS") || l.contains("BLACK"))        return "#555555";
        if (l.contains("WHITE") || l.contains("IVORY")
                || l.contains("GHOST") || l.contains("GLOWING")
                || l.contains("WINTER") || l.contains("DREAMY CLOUD")) return "#EEEEEE";
        if (l.contains("ORANGE WAVING"))                               return "#FF8C00";
        if (l.contains("ORANGE"))                                      return "#FF8C00";
        if (l.contains("RAINBOW"))                                     return "#FF4B4B";
        if (l.contains("GOLD"))                                        return "#FFD700";
        if (l.contains("YELLOW") || l.contains("SUNSHINE"))           return "#FFD700";
        if (l.contains("LIME"))                                        return "#32CD32";
        if (l.contains("GREEN") || l.contains("FOREST")
                || l.contains("MEAD") || l.contains("BRASIL")
                || l.contains("CHRISTMAS TREE") || l.contains("WITCH BREW")
                || l.contains("SPRING GARDEN"))                        return "#228B22";
        if (l.contains("MINT"))                                        return "#98FF98";
        if (l.contains("BLUE") || l.contains("OCEAN")
                || l.contains("WATER") || l.contains("AZURE")
                || l.contains("COOKIE MONSTER") || l.contains("AMERICA")) return "#4169E1";
        if (l.contains("ELECTRIC") || l.contains("ICY AURORA")
                || l.contains("MTN DEW"))                              return "#00FFFF";
        if (l.contains("AURORA") || l.contains("CYAN"))               return "#00C9FF";
        if (l.contains("PURPLE") || l.contains("VIOLET")
                || l.contains("WIZARD") || l.contains("CRYSTAL PULSE")) return "#8A2BE2";
        if (l.contains("PINK") || l.contains("CANDY")
                || l.contains("SWEET") || l.contains("CHERRY")
                || l.contains("BLUSH") || l.contains("EASTER")
                || l.contains("LUNAR") || l.contains("STARLIT")
                || l.contains("POINSETTIA") || l.contains("DAISY")
                || l.contains("COTTON") || l.contains("PEACH")
                || l.contains("SPRING LIGHT") || l.contains("PALE RAINBOW")) return "#FF69B4";
        if (l.contains("RED") || l.contains("SCARLET")
                || l.contains("VOLCANO") || l.contains("FLAME")
                || l.contains("FIRE") || l.contains("HALLOWEEN")
                || l.contains("WITCH POISON") || l.contains("PISCANDO")) return "#FF4444";
        if (l.contains("PUMPKIN"))                                     return "#FF7518";
        if (l.contains("DREAMTEAM"))                                   return "#00BFFF";
        if (l.contains("COSMIC"))                                      return "#9966CC";
        if (l.contains("EARTH"))                                       return "#8B6914";
        return "#fcc850"; // padrão: dourado indicando animação especial
    }

    /** Deixa só a primeira letra maiúscula (ex.: "rosa-quente" -> "Rosa-quente"). */
    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public Map<String, ClanColorEntry> getAll() {
        return colors;
    }

    /** Procura a entrada pela identidade (hex/gradiente) atualmente salva no clan. */
    public ClanColorEntry byGradiente(String gradiente) {
        if (gradiente == null) return null;
        for (ClanColorEntry e : colors.values()) {
            if (e.gradiente().equals(gradiente)) return e;
        }
        return null;
    }
}
