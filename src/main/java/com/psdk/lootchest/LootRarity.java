package com.psdk.lootchest;

import org.bukkit.Material;

/**
 * Raridades dos baús aleatórios espalhados pelo mapa.
 *
 * Cada raridade define seu visual (cor + nome do holograma), o ritmo de spawn
 * (quantos baús por ciclo e o intervalo em ticks) e as coordenadas fixas onde
 * pode aparecer (no mundo {@link LootChestManager#WORLD}).
 */
public enum LootRarity {

    NORMAL("BAÚ NORMAL", "<#a4a4a4>", Material.CHEST,
            7, 6000L,   // 7 por vez a cada 5 min
            new int[][]{
                    {674030, 30, -6418},
                    {674249, 23, -6165},
                    {674422, 23, -6246},
                    {674333, 11, -6087},
                    {674478, 12, -6448},
                    {674125, 12, -6175},
                    {674077,  8, -6238},
                    {674445,  7, -6538},
                    {674165, 11, -6519},
                    {674097, 12, -6465},
                    {674146, 21, -6429},
                    {674449, 11, -6144},
                    {674301,  9, -6219}
            }),

    RARO("BAÚ RARO", "<#71b0ec>", Material.CHEST,
            5, 12000L,  // 5 por vez a cada 10 min
            new int[][]{
                    {674161, 49, -6135},
                    {674204, 12, -6223},
                    {674343, 13, -6635},
                    {674198,  9, -6101},
                    {674114,  9, -6328},
                    {674165, 25, -6423},
                    {674361,  7, -6607},
                    {674386, 12, -6209},
                    {674404,  7, -6168},
                    {674289, 13, -6140}
            }),

    EPICO("BAÚ ÉPICO", "<#b85afc>", Material.CHEST,
            4, 24000L,  // 4 por vez a cada 20 min
            new int[][]{
                    {674502, 36, -6247},
                    {674470, 52, -6070},
                    {674544, 20, -6370},
                    {674083, 24, -6356},
                    {674288, 33, -6580},
                    {674129, 25, -6321},
                    {674453, 12, -6332}
            }),

    LENDARIO("BAÚ LENDÁRIO", "<#fcc850>", Material.CHEST,
            3, 48000L,  // 3 por vez a cada 40 min
            new int[][]{
                    {674338, 42, -6552},
                    {674410, 56, -6161},
                    {674370, 13, -6330},
                    {674375, 57, -6466},
                    {674190, 38, -6395},
                    {674159, 61, -6263},
                    {674426, 63, -6120}
            });

    private final String displayName;
    private final String color;
    private final Material block;
    private final int spawnCount;
    private final long intervalTicks;
    private final int[][] coords;

    LootRarity(String displayName, String color, Material block,
               int spawnCount, long intervalTicks, int[][] coords) {
        this.displayName = displayName;
        this.color = color;
        this.block = block;
        this.spawnCount = spawnCount;
        this.intervalTicks = intervalTicks;
        this.coords = coords;
    }

    /** Nome puro (sem cor) exibido no holograma, ex.: "BAÚ LENDÁRIO". */
    public String getDisplayName() { return displayName; }

    /** Cor em MiniMessage, ex.: "<#fcc850>". */
    public String getColor() { return color; }

    /** Texto MiniMessage do holograma — gradiente da paleta + negrito. */
    public String getHologramText() {
        String grad = switch (this) {
            case NORMAL   -> "<gradient:#cbd1d7:#a4a4a4:#848c94>";
            case RARO     -> "<gradient:#71b0ec:#cbd1d7:#71b0ec>";
            case EPICO    -> "<gradient:#b85afc:#af83ff:#b85afc>";
            case LENDARIO -> "<gradient:#fed44f:#fcc850:#fc9d1a>";
        };
        return grad + "<bold>" + displayName + "</bold></gradient>";
    }

    public Material getBlock() { return block; }
    public int getSpawnCount() { return spawnCount; }
    public long getIntervalTicks() { return intervalTicks; }
    public int[][] getCoords() { return coords; }

    public static LootRarity fromString(String s) {
        if (s == null) return null;
        return switch (s.toLowerCase()) {
            case "normal" -> NORMAL;
            case "raro", "rare" -> RARO;
            case "epico", "épico", "epic" -> EPICO;
            case "lendario", "lendário", "legendary" -> LENDARIO;
            default -> null;
        };
    }
}
