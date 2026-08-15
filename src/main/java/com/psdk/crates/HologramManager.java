package com.psdk.crates;

import com.psdk.PSDK;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.UUID;
import java.util.logging.Level;

public class HologramManager {

    private final PSDK plugin;
    private final CrateManager crateManager;

    public HologramManager(PSDK plugin, CrateManager crateManager) {
        this.plugin = plugin;
        this.crateManager = crateManager;
    }

    public void spawnAll() {
        for (Crate crate : crateManager.getAllCrates()) {
            if (crate.getLocal() != null) {
                spawnHologram(crate);
            }
        }
    }

    public void despawnAll() {
        for (Crate crate : crateManager.getAllCrates()) {
            despawnHologram(crate);
        }
    }

    public void spawnHologram(Crate crate) {
        Location loc = crate.getLocal();
        if (loc == null || loc.getWorld() == null) return;

        // CRÍTICO: garante o chunk carregado ANTES de procurar as entidades salvas.
        // No onEnable o chunk pode não estar carregado e getEntity(uuid) retornaria null,
        // fazendo o código spawnar entidades NOVAS e deixar as antigas órfãs (acumulando
        // Interactions empilhadas a cada restart -> clique na órfã não abre nada).
        if (!loc.getChunk().isLoaded()) loc.getChunk().load();

        String bdUUID = crate.getBlockDisplayUUID();
        String intUUID = crate.getInteractionUUID();

        if (bdUUID != null && !bdUUID.isEmpty() && intUUID != null && !intUUID.isEmpty()) {
            try {
                Entity bdEntity = plugin.getServer().getEntity(UUID.fromString(bdUUID));
                Entity intEntity = plugin.getServer().getEntity(UUID.fromString(intUUID));

                if ((bdEntity instanceof BlockDisplay || bdEntity instanceof ItemDisplay)
                        && intEntity instanceof Interaction interaction
                        && bdEntity.isValid() && intEntity.isValid()) {
                    // Algumas builds/reloads recriam a transformação visual com os valores padrão.
                    // A fonte da verdade agora é a crate no banco: reaplica sempre ao boot.
                    applySavedTransform(crate, (Display) bdEntity, interaction);
                    return;
                }
                if (bdEntity != null) bdEntity.remove();
                if (intEntity != null) intEntity.remove();
            } catch (IllegalArgumentException e) {
                plugin.getLogger().log(Level.WARNING, "UUID invalido para holograma da crate: " + crate.getNome());
            }
        }

        // Remove qualquer holograma/hitbox órfão acumulado no local (de restarts antigos)
        // antes de criar um novo conjunto, evitando entidades duplicadas empilhadas.
        cleanupStrayEntities(loc);

        Crate.Visual visual = crate.getVisual();
        boolean isCustom = visual == Crate.Visual.CUSTOM;
        boolean isBau = visual == Crate.Visual.BAU;

        float scale = isBau ? 2f : 3f;
        double offset = isBau ? -0.5 : -1.0;

        Location displayLoc = loc.clone().add(offset, 0, offset);
        Entity displayEntity;

        if (isCustom && crate.getCustomHologramItem() != null) {
            ItemStack item = crate.getCustomHologramItem();
            Location itemLoc = loc.clone().add(0.5, 1.8, 0.5);
            displayEntity = loc.getWorld().spawn(itemLoc, ItemDisplay.class, entity -> {
                entity.setItemStack(item);
                entity.setPersistent(true);
                entity.setInvulnerable(true);
                entity.setBillboard(Display.Billboard.FIXED);
                Transformation t = new Transformation(
                        new Vector3f(0f, 0f, 0f),
                        new AxisAngle4f(0f, 0f, 0f, 1f),
                        new Vector3f(2.5f, 2.5f, 2.5f),
                        new AxisAngle4f(0f, 0f, 0f, 1f)
                );
                entity.setTransformation(t);
            });
            scale = 2.5f;
        } else {
            Material material = isBau ? Material.CHEST : Material.ENDER_CHEST;
            final float finalScale = scale;
            displayEntity = loc.getWorld().spawn(displayLoc, BlockDisplay.class, entity -> {
                entity.setBlock(material.createBlockData());
                entity.setPersistent(true);
                entity.setInvulnerable(true);
                Transformation t = new Transformation(
                        new Vector3f(0f, 0f, 0f),
                        new AxisAngle4f(0f, 0f, 0f, 1f),
                        new Vector3f(finalScale, finalScale, finalScale),
                        new AxisAngle4f(0f, 0f, 0f, 1f)
                );
                entity.setTransformation(t);
            });
        }

        Location interactionLoc = loc.clone().add(0.5, 0, 0.5);
        final float interactionScale = scale;
        Interaction interaction = loc.getWorld().spawn(interactionLoc, Interaction.class, entity -> {
            entity.setInteractionWidth(interactionScale);
            entity.setInteractionHeight(interactionScale);
            entity.setPersistent(true);
            entity.setInvulnerable(true);
            entity.setResponsive(true);
        });

        crate.setBlockDisplayUUID(displayEntity.getUniqueId().toString());
        crate.setInteractionUUID(interaction.getUniqueId().toString());
        applySavedTransform(crate, (Display) displayEntity, interaction);
        crateManager.saveCrate(crate);
    }

    /** Retorna a escala padrão do visual quando a crate ainda não possui uma escala salva. */
    public float getEffectiveScale(Crate crate) {
        if (crate.getDisplayScale() > 0.0f) return crate.getDisplayScale();
        if (crate.getVisual() == Crate.Visual.CUSTOM) return 2.5f;
        return crate.getVisual() == Crate.Visual.BAU ? 2.0f : 3.0f;
    }

    /**
     * Reaplica rotação/escala persistidas às entidades atuais da crate.
     * Retorna false se o Display/Interaction ainda não estiverem carregados.
     */
    public boolean applySavedTransform(Crate crate) {
        if (crate == null || crate.getLocal() == null || crate.getLocal().getWorld() == null) return false;
        if (!crate.getLocal().getChunk().isLoaded()) crate.getLocal().getChunk().load();
        try {
            Entity d = crate.getBlockDisplayUUID() == null || crate.getBlockDisplayUUID().isBlank()
                    ? null : plugin.getServer().getEntity(UUID.fromString(crate.getBlockDisplayUUID()));
            Entity i = crate.getInteractionUUID() == null || crate.getInteractionUUID().isBlank()
                    ? null : plugin.getServer().getEntity(UUID.fromString(crate.getInteractionUUID()));
            if (!(d instanceof Display display) || !(i instanceof Interaction interaction)) return false;
            applyTransform(crate, display, interaction, crate.getRotationY());
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private void applySavedTransform(Crate crate, Display display, Interaction interaction) {
        applyTransform(crate, display, interaction, crate.getRotationY());
    }

    /**
     * Rotaciona mantendo o centro visual X/Z fixo. BlockDisplay usa a origem em um
     * canto do bloco; sem compensar o pivô ele "orbita" ao redor do canto em vez de
     * girar parado. A translação abaixo compensa esse pivô em cada frame.
     */
    private void applyTransform(Crate crate, Display display, Interaction interaction, float angle) {
        float scale = Math.max(0.10f, Math.min(10.0f, getEffectiveScale(crate)));
        Transformation current = display.getTransformation();

        AxisAngle4f targetRotation = new AxisAngle4f(
                (float) Math.toRadians(angle), 0f, 1f, 0f);
        AxisAngle4f identityRotation = new AxisAngle4f(0f, 0f, 0f, 1f);
        Vector3f currentTranslation = current.getTranslation();
        // Não usa o copy-constructor Vector3f(Vector3f): algumas builds do Paper 1.21.11
        // expõem uma versão do JOML onde esse descritor não existe em runtime.
        Vector3f translation = new Vector3f(currentTranslation.x, currentTranslation.y, currentTranslation.z);

        if (display instanceof BlockDisplay && crate.getLocal() != null) {
            // Migra a âncora horizontal para o centro real da crate sem alterar o Y
            // (o /caixa mover cima/baixo continua funcionando).
            Location currentLoc = display.getLocation();
            double centerX = crate.getLocal().getX() + 0.5;
            double centerZ = crate.getLocal().getZ() + 0.5;
            if (Math.abs(currentLoc.getX() - centerX) > 0.0001
                    || Math.abs(currentLoc.getZ() - centerZ) > 0.0001) {
                currentLoc.setX(centerX);
                currentLoc.setZ(centerZ);
                display.teleport(currentLoc);
            }

            // Centro local do bloco após escala = (scale/2, scale/2) em X/Z.
            // Compensamos R * centro para que o centro mundial não se mova ao girar.
            float half = scale * 0.5f;
            double rad = Math.toRadians(angle);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float rotatedX = cos * half + sin * half;
            float rotatedZ = -sin * half + cos * half;
            translation.set(-rotatedX, current.getTranslation().y, -rotatedZ);
        } else {
            // ItemDisplay já usa uma origem central apropriada para girar no lugar.
            translation.set(0f, current.getTranslation().y, 0f);
        }

        display.setTransformation(new Transformation(
                translation,
                targetRotation,
                new Vector3f(scale, scale, scale),
                identityRotation
        ));

        interaction.setInteractionWidth(scale);
        interaction.setInteractionHeight(scale);
    }

    public void despawnHologram(Crate crate) {
        removeByUUID(crate.getBlockDisplayUUID());
        removeByUUID(crate.getInteractionUUID());
    }

    private void removeByUUID(String uuidStr) {
        if (uuidStr == null || uuidStr.isEmpty()) return;
        try {
            Entity entity = plugin.getServer().getEntity(UUID.fromString(uuidStr));
            if (entity != null) entity.remove();
        } catch (IllegalArgumentException ignored) {}
    }

    /**
     * Remove Interactions/Displays órfãos perto do local da crate (sobras de restarts
     * anteriores onde os UUIDs ficaram dessincronizados). Só roda quando vamos respawnar
     * um conjunto novo, então não mexe em hologramas válidos já existentes.
     */
    private void cleanupStrayEntities(Location loc) {
        if (loc.getWorld() == null) return;
        Location center = loc.clone().add(0.5, 0.5, 0.5);
        for (Entity e : loc.getWorld().getNearbyEntities(center, 1.6, 2.0, 1.6)) {
            if (e instanceof Interaction || e instanceof BlockDisplay || e instanceof ItemDisplay) {
                e.remove();
            }
        }
    }
}
