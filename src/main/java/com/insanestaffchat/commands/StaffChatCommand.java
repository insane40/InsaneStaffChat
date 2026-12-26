package com.insanestaffchat.commands;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.managers.ColorUtil;
import com.insanestaffchat.managers.RankProvider;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class StaffChatCommand implements CommandExecutor, TabCompleter {
    private final InsaneStaffChat plugin;
    private final Set<UUID> toggled = ConcurrentHashMap.newKeySet();

    public StaffChatCommand(InsaneStaffChat plugin) { this.plugin = plugin; }

    public boolean isToggled(UUID uuid) { return toggled.contains(uuid); }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!player.hasPermission("staffchat.admin")) {
                plugin.messages().send(player, "no-permission");
                return true;
            }
            plugin.reloadPlugin();
            plugin.messages().send(player, "reload");
            return true;
        }
        if (!player.hasPermission("staffchat.use")) {
            plugin.messages().send(player, "no-permission");
            return true;
        }
        plugin.staff().registerIfEligible(player);
        if (args.length == 0) {
            if (toggled.remove(player.getUniqueId())) plugin.messages().send(player, "chat-disabled");
            else {
                toggled.add(player.getUniqueId());
                plugin.messages().send(player, "chat-enabled");
            }
            return true;
        }
        String message = String.join(" ", args).trim();
        if (message.isEmpty()) {
            plugin.messages().send(player, "message-empty");
            return true;
        }
        sendStaffMessage(player, message);
        return true;
    }

    public void sendStaffMessage(Player sender, String message) {
        String format = plugin.getConfig().getString("staff-chat.format", "{prefix} &d{player} &8» &f{message}");
        String rank = RankProvider.rank(sender);
        String rendered = render(format.replace("{prefix}", plugin.getConfig().getString("prefix", "")),
                rank, sender.getName(), message);
        String colored = ColorUtil.color(rendered);
        boolean requireToggle = plugin.getConfig().getBoolean("staff-chat.require-toggle-to-receive", true);
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (!target.hasPermission("staffchat.use") || !plugin.pins().isAuthenticated(target)) continue;
            if (requireToggle && !isToggled(target.getUniqueId())) continue;
            target.sendMessage(colored);
        }
        plugin.discordLog().chat(sender, message, true);
    }

    /** {message} is filled in last, so placeholders typed in a message stay as typed. */
    static String render(String format, String rank, String player, String message) {
        if (rank.isEmpty()) format = format.replace("{rank} ", "");
        return format.replace("{rank}", rank).replace("{player}", player).replace("{message}", message);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("staffchat.admin")) {
            return Collections.singletonList("reload");
        }
        return Collections.emptyList();
    }
}
