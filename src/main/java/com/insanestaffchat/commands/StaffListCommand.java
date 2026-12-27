package com.insanestaffchat.commands;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.managers.LuckPermsCheck;
import com.insanestaffchat.managers.Perms;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** /staff list */
public final class StaffListCommand implements CommandExecutor, TabCompleter {
    private record Entry(UUID uuid, String name, boolean online, boolean needsCheck) {}

    private final InsaneStaffChat plugin;

    public StaffListCommand(InsaneStaffChat plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(Perms.USE)) plugin.messages().send(sender, "no-permission");
        else if (args.length == 1 && args[0].equalsIgnoreCase("list")) show(sender);
        else plugin.messages().send(sender, "help-list");
        return true;
    }

    /** Everyone with staffchat.use who is online, or has joined before. */
    public void show(CommandSender sender) {
        Map<UUID, String> known = new LinkedHashMap<>(plugin.staff().known());
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission(Perms.USE)) known.put(player.getUniqueId(), player.getName());
        }
        boolean luckPerms = Bukkit.getPluginManager().getPlugin("LuckPerms") != null;
        List<Entry> entries = new ArrayList<>();
        known.forEach((uuid, name) -> {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null) {
                if (online.hasPermission(Perms.USE)) entries.add(new Entry(uuid, name, true, false));
            } else {
                boolean check = luckPerms && !Bukkit.getOfflinePlayer(uuid).isOp();
                entries.add(new Entry(uuid, name, false, check));
            }
        });

        // Loading offline users can touch a database, so it happens off the main thread.
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            entries.removeIf(entry -> entry.needsCheck() && !stillStaff(entry.uuid()));
            entries.sort(Comparator.comparing((Entry e) -> !e.online()).thenComparing(e -> e.name().toLowerCase()));
            Bukkit.getScheduler().runTask(plugin, () -> {
                plugin.messages().send(sender, entries.isEmpty() ? "list-empty" : "list-header");
                for (Entry entry : entries) {
                    sender.sendMessage(plugin.messages().get(entry.online() ? "list-online" : "list-offline")
                            .replace("{player}", entry.name()));
                }
            });
        });
    }

    private boolean stillStaff(UUID uuid) {
        try {
            return LuckPermsCheck.has(uuid, Perms.USE);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Could not check staff permission: " + e.getMessage());
            return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission(Perms.USE) && "list".startsWith(args[0].toLowerCase())) {
            return List.of("list");
        }
        return List.of();
    }
}
