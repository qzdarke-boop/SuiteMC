package com.psdk.pitems;

import com.psdk.PSDK;
import com.psdk.pitems.PSDKItems;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class PItemCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public PItemCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("psdk.pitem")) {
            sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#e22c27>Voce nao tem permissao para isso!"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#fcc850>Uso: /pitem <jogador> <item> <tempo>"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#e22c27>Jogador nao encontrado!"));
            return true;
        }

        String itemArg = args[1];
        String timeArg = args[2];

        long duration = PSDKItems.parseTime(timeArg);
        if (duration <= 0) {
            sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#e22c27>Tempo invalido! Exemplos: 10d, 5h, 1d12h"));
            return true;
        }

        ItemStack item;

        if (itemArg.startsWith("nexo:")) {
            String nexoId = itemArg.substring(5);
            item = tryCreateNexoRaw(nexoId, duration);
            if (item == null) {
                sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#e22c27>Item Nexo <#fcc850>" + nexoId + " <#e22c27>nao encontrado!"));
                return true;
            }
        } else {
            PSDKItems.ItemType type = PSDKItems.ItemType.fromId(itemArg);
            if (type == null) {
                sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#e22c27>Item <#fcc850>" + itemArg + " <#e22c27>nao encontrado!"));
                sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#a4a4a4>Itens disponiveis: " +
                        Arrays.stream(PSDKItems.ItemType.values())
                                .map(PSDKItems.ItemType::getId)
                                .collect(Collectors.joining(", "))));
                return true;
            }
            item = PSDKItems.create(type, duration);
        }

        Map<Integer, ItemStack> overflow = target.getInventory().addItem(item);
        if (!overflow.isEmpty()) {
            for (ItemStack drop : overflow.values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), drop);
            }
            sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#fcc850>Inventario cheio, item dropado no chao!"));
        }

        sender.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#10fc46>Item <#fcc850>" + itemArg +
                " <#10fc46>dado para <#fcc850>" + target.getName() + " <#10fc46>com duracao de <#fcc850>" + timeArg + "<#10fc46>!"));
        return true;
    }

    private ItemStack tryCreateNexoRaw(String nexoId, long durationMillis) {
        try {
            Class<?> nexoItems = Class.forName("com.nexomc.nexo.api.NexoItems");
            Method exists = nexoItems.getMethod("exists", String.class);
            if (!(boolean) exists.invoke(null, nexoId)) return null;
            Method itemFromId = nexoItems.getMethod("itemFromId", String.class);
            Object builder = itemFromId.invoke(null, nexoId);
            if (builder == null) return null;
            Method build = builder.getClass().getMethod("build");
            ItemStack item = (ItemStack) build.invoke(builder);
            if (item == null) return null;

            var meta = item.getItemMeta();
            if (meta != null) {
                meta.getPersistentDataContainer().set(PSDKItems.getKeyItemType(), org.bukkit.persistence.PersistentDataType.STRING, "nexo:" + nexoId);
                meta.getPersistentDataContainer().set(PSDKItems.getKeyExpireTime(), org.bukkit.persistence.PersistentDataType.LONG, System.currentTimeMillis() + durationMillis);
                item.setItemMeta(meta);
            }
            return item;
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("psdk.pitem")) return List.of();

        if (args.length == 1) {
            return filter(
                    Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()),
                    args[0]);
        }

        if (args.length == 2) {
            List<String> items = new ArrayList<>();
            for (PSDKItems.ItemType type : PSDKItems.ItemType.values()) {
                items.add(type.getId());
            }
            return filter(items, args[1]);
        }

        if (args.length == 3) {
            return filter(List.of("10d", "7d", "5d", "3d", "1d", "12h", "1d12h"), args[2]);
        }

        return List.of();
    }

    private List<String> filter(List<String> options, String prefix) {
        return options.stream()
                .filter(s -> s.toLowerCase().startsWith(prefix.toLowerCase()))
                .collect(Collectors.toList());
    }
}
