package com.rede.wins.proxy.command;

import com.rede.wins.common.CommandPayload;
import com.rede.wins.proxy.WinsProxy;
import com.rede.wins.proxy.resolve.PlayerResolver;
import com.rede.wins.proxy.storage.WinsRecord;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class WinsCommand implements SimpleCommand {
    private final WinsProxy plugin;

    public WinsCommand(WinsProxy plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(Invocation invocation) {
        execute(invocation.source(), invocation.arguments(), invocation.source()::sendMessage);
    }

    public CompletableFuture<Void> executeForwarded(CommandPayload payload, Consumer<String> reply) {
        ForwardedSource source = new ForwardedSource(reply);
        return execute(source, payload.args.toArray(String[]::new), component ->
                reply.accept(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(component)));
    }

    private CompletableFuture<Void> execute(CommandSource source, String[] args, Consumer<Component> reply) {
        String prefix = plugin.getConfig().getString("messages.prefix", "&7[&eWins&7] &r");
        if (args.length == 0) {
            reply.accept(ColorUtil.color(plugin.getConfig().getString("messages.usage", "")));
            return CompletableFuture.completedFuture(null);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> handleReload(source, prefix, reply);
            case "broadcast" -> handleBroadcast(source, args, prefix, reply);
            case "list" -> handleList(source, prefix, reply);
            case "import" -> handleImport(source, prefix, reply);
            case "refresh", "sync" -> handleRefresh(source, prefix, reply);
            case "resetall" -> handleResetAll(source, prefix, reply);
            case "reset" -> {
                if (args.length < 2) {
                    reply.accept(ColorUtil.color(plugin.getConfig().getString("messages.usage", "")));
                    return CompletableFuture.completedFuture(null);
                }
                if (isResetAllTarget(args[1])) {
                    handleResetAll(source, prefix, reply);
                    return CompletableFuture.completedFuture(null);
                }
                return mutate(source, args[1], prefix, reply, "wins.reset", (uuid, name) -> {
                    plugin.getService().reset(uuid, name);
                    reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.reset-success", "")
                            .replace("{player}", name)));
                    publishChange(new WinsRecord(uuid, name, 0));
                });
            }
            case "set", "add", "remove" -> {
                if (args.length < 3) {
                    reply.accept(ColorUtil.color(plugin.getConfig().getString("messages.usage", "")));
                    return CompletableFuture.completedFuture(null);
                }
                int amount;
                try {
                    amount = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.invalid-amount", "")));
                    return CompletableFuture.completedFuture(null);
                }
                String permission = "wins." + sub;
                return mutate(source, args[1], prefix, reply, permission, (uuid, name) -> {
                    int previous = plugin.getService().getWins(uuid);
                    WinsRecord result = switch (sub) {
                        case "set" -> plugin.getService().setWins(uuid, name, amount);
                        case "add" -> plugin.getService().addWins(uuid, name, amount);
                        default -> plugin.getService().removeWins(uuid, name, amount);
                    };
                    String path = switch (sub) {
                        case "set" -> "messages.set-success";
                        case "add" -> "messages.add-success";
                        default -> "messages.remove-success";
                    };
                    reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString(path, "")
                            .replace("{player}", name)
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{total}", String.valueOf(result.wins()))));
                    publishChange(result);
                    if ("add".equals(sub) || ("set".equals(sub) && result.wins() > previous)) {
                        int gained = "add".equals(sub) ? amount : result.wins() - previous;
                        if (gained > 0) {
                            plugin.getNetwork().publishBroadcast(plugin.getService().broadcastOf(result, gained));
                        }
                    }
                });
            }
            default -> reply.accept(ColorUtil.color(plugin.getConfig().getString("messages.usage", "")));
        }
        return CompletableFuture.completedFuture(null);
    }

    private static boolean isResetAllTarget(String target) {
        String value = target.toLowerCase(Locale.ROOT);
        return value.equals("@a") || value.equals("all") || value.equals("*") || value.equals("todos");
    }

    private void publishChange(WinsRecord record) {
        plugin.getNetwork().publishPlayerUpdate(record);
        plugin.getNetwork().publishSnapshot();
    }

    private CompletableFuture<Void> mutate(CommandSource source, String targetName, String prefix, Consumer<Component> reply,
                        String permission, Mutation mutation) {
        if (!source.hasPermission(permission)) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.no-permission", "")));
            return CompletableFuture.completedFuture(null);
        }
        return plugin.getResolver().resolve(targetName).thenAccept(optional -> {
            if (optional.isEmpty()) {
                reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.player-not-found", "")
                        .replace("{player}", targetName)));
                return;
            }
            PlayerResolver.ResolvedPlayer resolved = optional.get();
            mutation.apply(resolved.uuid(), resolved.name());
        }).exceptionally(error -> {
            reply.accept(ColorUtil.color(prefix + "&cFalha ao resolver o jogador."));
            return null;
        });
    }

    private void handleReload(CommandSource source, String prefix, Consumer<Component> reply) {
        if (!source.hasPermission("wins.reload")) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.no-permission", "")));
            return;
        }
        plugin.reload();
        reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.reload-success", "")));
    }

    private void handleBroadcast(CommandSource source, String[] args, String prefix, Consumer<Component> reply) {
        if (!source.hasPermission("wins.broadcast")) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.no-permission", "")));
            return;
        }
        if (args.length < 2) {
            boolean on = plugin.getConfig().getBoolean("broadcast.enabled", true);
            reply.accept(ColorUtil.color(prefix + "&cUso: /wins broadcast <on|off>"));
            reply.accept(ColorUtil.color(prefix + "&eEstado atual: " + (on ? "&aON" : "&cOFF")));
            return;
        }
        String state = args[1].toLowerCase(Locale.ROOT);
        if (state.equals("on")) {
            plugin.getConfig().set("broadcast.enabled", true);
            plugin.getConfig().save();
            reply.accept(ColorUtil.color(prefix + "&aAnuncios de wins ativados!"));
        } else if (state.equals("off")) {
            plugin.getConfig().set("broadcast.enabled", false);
            plugin.getConfig().save();
            reply.accept(ColorUtil.color(prefix + "&cAnuncios de wins desativados!"));
        } else {
            reply.accept(ColorUtil.color(prefix + "&cUso: /wins broadcast <on|off>"));
        }
    }

    private void handleList(CommandSource source, String prefix, Consumer<Component> reply) {
        if (!source.hasPermission("wins.list") && !source.hasPermission("wins.admin")) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.no-permission", "")));
            return;
        }
        List<WinsRecord> sorted = plugin.getService().listAll();
        reply.accept(Component.empty());
        reply.accept(Component.text("========== ", NamedTextColor.YELLOW)
                .append(Component.text("Lista de Wins", NamedTextColor.GOLD))
                .append(Component.text(" ==========", NamedTextColor.YELLOW)));
        reply.accept(Component.empty());
        if (sorted.isEmpty()) {
            reply.accept(Component.text("  Nenhum jogador com wins registrado.", NamedTextColor.GRAY));
        } else {
            int rank = 1;
            for (WinsRecord record : sorted) {
                NamedTextColor color = switch (rank) {
                    case 1 -> NamedTextColor.GOLD;
                    case 2 -> NamedTextColor.GRAY;
                    case 3 -> NamedTextColor.DARK_RED;
                    default -> NamedTextColor.WHITE;
                };
                reply.accept(Component.text("  #" + rank + " ", color)
                        .append(Component.text(record.name(), NamedTextColor.WHITE))
                        .append(Component.text(" - ", NamedTextColor.GRAY))
                        .append(Component.text(record.wins() + " wins", NamedTextColor.YELLOW)));
                rank++;
            }
        }
        reply.accept(Component.empty());
        reply.accept(Component.text("  Total: ", NamedTextColor.GRAY)
                .append(Component.text(sorted.size() + " jogadores", NamedTextColor.WHITE)));
        reply.accept(Component.text("======================================", NamedTextColor.YELLOW));
        reply.accept(Component.empty());
    }

    private void handleRefresh(CommandSource source, String prefix, Consumer<Component> reply) {
        if (!source.hasPermission("wins.reload") && !source.hasPermission("wins.admin") && !source.hasPermission("wins.list")) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.no-permission", "")));
            return;
        }
        plugin.getNetwork().publishSnapshot();
        reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.refresh-success",
                "&aLista, placeholders e hologramas sincronizados em todos os servidores.")));
    }

    private void handleResetAll(CommandSource source, String prefix, Consumer<Component> reply) {
        if (!source.hasPermission("wins.reset")) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.no-permission", "")));
            return;
        }
        plugin.getService().resetAll();
        plugin.getNetwork().publishResetAll();
        plugin.getNetwork().publishSnapshot();
        reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.reset-all-success", "")));
    }

    private void handleImport(CommandSource source, String prefix, Consumer<Component> reply) {
        if (!source.hasPermission("wins.admin") && !source.hasPermission("wins.reload")) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.no-permission", "")));
            return;
        }
        List<WinsRecord> records = plugin.getImporter().loadFromImportFolder();
        if (records.isEmpty()) {
            reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.import-empty", "")));
            return;
        }
        int imported = plugin.getService().importPreservingMax(records);
        plugin.getNetwork().publishSnapshot();
        reply.accept(ColorUtil.color(prefix + plugin.getConfig().getString("messages.import-success", "")
                .replace("{amount}", String.valueOf(imported))));
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        String[] args = invocation.arguments();
        List<String> completions = new ArrayList<>();
        if (args.length <= 1) {
            String input = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            for (String sub : List.of("set", "add", "remove", "reset", "resetall", "list", "refresh", "broadcast", "import", "reload")) {
                if (sub.startsWith(input)) completions.add(sub);
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            String input = args[1].toLowerCase(Locale.ROOT);
            if (List.of("set", "add", "remove", "reset").contains(sub)) {
                if (sub.equals("reset")) {
                    for (String all : List.of("@a", "all", "todos")) {
                        if (all.startsWith(input)) completions.add(all);
                    }
                }
                for (Player player : plugin.getProxy().getAllPlayers()) {
                    if (player.getUsername().toLowerCase(Locale.ROOT).startsWith(input)) {
                        completions.add(player.getUsername());
                    }
                }
            } else if (sub.equals("broadcast")) {
                if ("on".startsWith(input)) completions.add("on");
                if ("off".startsWith(input)) completions.add("off");
            }
        }
        return CompletableFuture.completedFuture(completions);
    }

    @FunctionalInterface
    private interface Mutation {
        void apply(java.util.UUID uuid, String name);
    }

    private static final class ForwardedSource implements CommandSource {
        private final Consumer<String> reply;

        private ForwardedSource(Consumer<String> reply) {
            this.reply = reply;
        }

        @Override
        public com.velocitypowered.api.permission.Tristate getPermissionValue(String permission) {
            return com.velocitypowered.api.permission.Tristate.TRUE;
        }

        @Override
        public void sendMessage(net.kyori.adventure.identity.Identity source, Component message, net.kyori.adventure.audience.MessageType type) {
            reply.accept(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(message));
        }
    }
}
