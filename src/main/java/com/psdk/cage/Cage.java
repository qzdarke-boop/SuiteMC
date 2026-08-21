package com.psdk.cage;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Slab;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Modelo de uma Jaula ativa (item especial). Cubo de 10x10x10 alinhado aos eixos,
 * com PAREDE DUPLA de vidro vermelho ({@link #WALL} camadas) e interior oco 6x6x6.
 *
 * <p>Guarda tudo o que o {@link CageManager} precisa para operar e limpar:
 * ID único, dono, mundo, limites (que já englobam as DUAS camadas), contador de
 * tentativas, estado ativo, momento de criação e a lista de blocos temporários
 * (com o estado ORIGINAL para restaurar).
 */
public class Cage {

    /**
     * Espessura (em blocos) da casca de vidro. Parede dupla = 2 camadas concêntricas
     * que envolvem completamente o interior, sem furos em quinas/arestas. É a fonte
     * ÚNICA usada tanto por este modelo quanto pelo {@link CageManager} para separar
     * "casca" de "interior oco" — mantendo o interior 6x6x6 idêntico ao original.
     */
    public static final int WALL = 2;

    /**
     * Um bloco da casca: posição + BlockData que deverá ser restaurado quando a Jaula
     * encerrar. O {@code originalData} é MUTÁVEL de propósito: quando um reset da arena
     * altera o terreno enquanto a Jaula está ativa, o {@link CageManager} atualiza aqui
     * o "estado de restauração pendente" (o bloco correto pós-reset), para que ao destruir
     * a Jaula ela restaure o estado ATUAL da arena e não desfaça o reset.
     */
    public static final class TempBlock {
        private final int x, y, z;
        private String originalData;

        public TempBlock(int x, int y, int z, String originalData) {
            this.x = x; this.y = y; this.z = z;
            this.originalData = originalData;
        }

        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }
        public String originalData() { return originalData; }
        void setOriginalData(String data) { this.originalData = data; }
    }

    private final UUID id;
    private final UUID owner;
    private final String world;
    private final int minX, minY, minZ;
    private final int maxX, maxY, maxZ;
    private final long createdAt;
    private final List<TempBlock> tempBlocks;
    /** Índice O(1) por coordenada empacotada → TempBlock (para atualização de restauração). */
    private final Map<Long, TempBlock> byCoord = new HashMap<>();

    private int hits = 0;
    private boolean active = true;

    public Cage(UUID id, UUID owner, String world,
                int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                long createdAt, List<TempBlock> tempBlocks) {
        this.id = id;
        this.owner = owner;
        this.world = world;
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
        this.createdAt = createdAt;
        this.tempBlocks = tempBlocks;
        for (TempBlock tb : tempBlocks) {
            byCoord.put(packLocal(tb.x(), tb.y(), tb.z()), tb);
        }
    }

    // Mesmo empacotamento do CageManager/ArenaManager (26 bits x/z, 12 bits y).
    private static long packLocal(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF))
                | ((long) (z & 0x3FFFFFF) << 26)
                | ((long) (y & 0xFFF) << 52);
    }

    /**
     * True se {@code (x,y,z)} é um bloco da casca desta Jaula (registrado como TempBlock).
     */
    public boolean isShellBlock(int x, int y, int z) {
        return byCoord.containsKey(packLocal(x, y, z));
    }

    /**
     * Atualiza o estado de restauração pendente de um bloco da casca (usado pelo reset da
     * arena para que a Jaula, ao ser destruída, restaure o terreno pós-reset e não o antigo).
     * @return {@code true} se a coordenada pertence à casca e foi atualizada.
     */
    public boolean updateRestoreState(int x, int y, int z, String newData) {
        TempBlock tb = byCoord.get(packLocal(x, y, z));
        if (tb == null || newData == null) return false;
        tb.setOriginalData(newData);
        return true;
    }

    public UUID getId()               { return id; }
    public UUID getOwner()            { return owner; }
    public String getWorld()          { return world; }
    public int getMinX()              { return minX; }
    public int getMinY()              { return minY; }
    public int getMinZ()              { return minZ; }
    public int getMaxX()              { return maxX; }
    public int getMaxY()              { return maxY; }
    public int getMaxZ()              { return maxZ; }
    public long getCreatedAt()        { return createdAt; }
    public List<TempBlock> getTempBlocks() { return tempBlocks; }

    public int getHits()              { return hits; }
    public void addHit()              { hits++; }
    public boolean isActive()         { return active; }
    public void setActive(boolean a)  { active = a; }

    /** Primeiros 10s após criar: ninguém dentro pode avançar as 5 quebras. */
    public static final long BREAK_LOCK_MS = 10_000L;

    public boolean isBreakLocked() {
        return System.currentTimeMillis() - createdAt < BREAK_LOCK_MS;
    }

    /** Segundos restantes da trava de quebra (0 se já liberou). */
    public int breakLockSecondsLeft() {
        long left = BREAK_LOCK_MS - (System.currentTimeMillis() - createdAt);
        if (left <= 0) return 0;
        return (int) Math.ceil(left / 1000.0);
    }

    /** Empurra a localização para dentro do interior oco (pérola no vidro de dentro). */
    public Location clampToInterior(Location dest) {
        if (dest == null) return dest;
        Location c = dest.clone();
        c.setX(Math.min(maxX - WALL + 0.7, Math.max(minX + WALL + 0.3, c.getX())));
        c.setY(Math.min(maxY - WALL + 0.7, Math.max(minY + WALL + 0.1, c.getY())));
        c.setZ(Math.min(maxZ - WALL + 0.7, Math.max(minZ + WALL + 0.3, c.getZ())));
        return c;
    }

    /** Centro geométrico do cubo (para efeitos). */
    public double centerX() { return (minX + maxX + 1) / 2.0; }
    public double centerY() { return (minY + maxY + 1) / 2.0; }
    public double centerZ() { return (minZ + maxZ + 1) / 2.0; }

    /**
     * True se o ponto está no INTERIOR oco (afastado {@link #WALL} blocos de cada face,
     * ou seja, além das DUAS camadas de vidro). Mantém o interior 6x6x6 inalterado.
     */
    public boolean isInsideInterior(int x, int y, int z) {
        return x >= minX + WALL && x <= maxX - WALL
                && y >= minY + WALL && y <= maxY - WALL
                && z >= minZ + WALL && z <= maxZ - WALL;
    }

    /**
     * True se a localização está fisicamente no interior desta Jaula (mesmo mundo).
     *
     * <p>Além do volume inteiro normal, aceita corretamente jogador em cima de uma slab
     * inferior preservada no piso. Nesse caso os pés ficam em Y + 0.5 dentro do bloco da
     * slab, meio bloco abaixo do primeiro Y inteiro do interior. A checagem antiga usava
     * apenas {@code getBlockY()} e interpretava essa posição válida como lado de fora,
     * fazendo o PlayerMoveEvent puxar o jogador de volta e causando o travamento/jitter.</p>
     */
    public boolean isInsideInterior(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        if (!loc.getWorld().getName().equals(world)) return false;

        int bx = loc.getBlockX();
        int by = loc.getBlockY();
        int bz = loc.getBlockZ();

        // Caminho normal: interior por blocos inteiros.
        if (isInsideInterior(bx, by, bz)) return true;

        // Correção para slab BOTTOM usada como piso natural da Jaula.
        // X/Z ainda precisam estar no interior; só flexibilizamos o Y físico do pé.
        if (bx < minX + WALL || bx > maxX - WALL
                || bz < minZ + WALL || bz > maxZ - WALL) {
            return false;
        }

        final int firstInteriorY = minY + WALL;
        final double y = loc.getY();
        if (y < firstInteriorY - 0.55D || y >= firstInteriorY) return false;

        Block support = loc.getWorld().getBlockAt(bx, firstInteriorY - 1, bz);
        if (!(support.getBlockData() instanceof Slab slab)) return false;
        if (slab.getType() != Slab.Type.BOTTOM) return false;

        double slabTop = support.getY() + 0.5D;
        return Math.abs(y - slabTop) <= 0.075D;
    }

    /** True se o bounding box (inclusive a casca) desta Jaula intercepta outro. */
    public boolean intersectsBox(String otherWorld,
                                 int oMinX, int oMinY, int oMinZ,
                                 int oMaxX, int oMaxY, int oMaxZ) {
        if (!world.equals(otherWorld)) return false;
        return minX <= oMaxX && maxX >= oMinX
                && minY <= oMaxY && maxY >= oMinY
                && minZ <= oMaxZ && maxZ >= oMinZ;
    }
}
