package com.insanestaffchat.commands;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.managers.ColorUtil;
import com.insanestaffchat.managers.Perms;
import com.insanestaffchat.managers.Placeholders;
import com.insanestaffchat.managers.RankProvider;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** /staffchat and its short form /sc. */
public final class StaffChatCommand implements CommandExecutor, TabCompleter {
    private final InsaneStaffChat plugin;
    private final Set<UUID> toggled = ConcurrentHashMap.newKeySet();

    public StaffChatCommand(InsaneStaffChat plugin) { this.plugin = plugin; }

    public boolean isToggled(UUID uuid) { return toggled.contains(uuid); }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!Perms.any(sender)) {
            plugin.messages().send(sender, "no-permission");
            return true;
        }
        switch (args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT)) {
            case "toggle" -> toggle(sender);
            case "list" -> { if (allowed(sender, Perms.USE)) plugin.staffList().show(sender); }
            case "reload" -> {
                if (allowed(sender, Perms.RELOAD)) {
                    plugin.reloadPlugin();
                    plugin.messages().send(sender, "reload");
                }
            }
            case "pinchange" -> changeOtherPin(sender, args);
            case "announcement" -> announcement(sender, args);
            case "admin" -> adminChat(sender, args);
            default -> help(sender);
        }
        return true;
    }

    private boolean allowed(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) return true;
        plugin.messages().send(sender, "no-permission");
        return false;
    }

    /** Only lists what this sender is allowed to run. */
    private void help(CommandSender sender) {
        plugin.messages().send(sender, "help-header");
        if (sender.hasPermission(Perms.USE)) {
            plugin.messages().send(sender, "help-toggle");
            plugin.messages().send(sender, "help-list");
        }
        if (sender instanceof Player player && plugin.getConfig().getBoolean("ownpinchange", true)
                && plugin.pins().hasPin(player.getUniqueId())) plugin.messages().send(sender, "help-pinchange-own");
        if (sender.hasPermission(Perms.PINCHANGE_OTHER)) plugin.messages().send(sender, "help-pinchange-other");
        if (sender.hasPermission(Perms.ANNOUNCE_GLOBAL)) plugin.messages().send(sender, "help-announce-global");
        if (sender.hasPermission(Perms.ANNOUNCE_STAFF)) plugin.messages().send(sender, "help-announce-staff");
        if (sender.hasPermission(Perms.TOGGLE_OTHER)) plugin.messages().send(sender, "help-admin-chat");
        if (sender.hasPermission(Perms.RELOAD)) plugin.messages().send(sender, "help-reload");
    }

    private void toggle(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return;
        }
        if (!allowed(player, Perms.USE)) return;
        plugin.staff().registerIfEligible(player);
        setToggled(player, !isToggled(player.getUniqueId()));
    }

    private void setToggled(Player player, boolean on) {
        if (on) toggled.add(player.getUniqueId());
        else toggled.remove(player.getUniqueId());
        plugin.messages().send(player, on ? "chat-enabled" : "chat-disabled");
    }

    private void changeOtherPin(CommandSender sender, String[] args) {
        if (!allowed(sender, Perms.PINCHANGE_OTHER)) return;
        if (args.length != 2) {
            plugin.messages().send(sender, "help-pinchange-other");
            return;
        }
        UUID target = null;
        String name = args[1];
        Player online = Bukkit.getPlayerExact(name);
        if (online != null && Perms.any(online)) {
            target = online.getUniqueId();
            name = online.getName();
        } else {
            for (Map.Entry<UUID, String> entry : plugin.staff().known().entrySet()) {
                if (entry.getValue().equalsIgnoreCase(name)) {
                    target = entry.getKey();
                    name = entry.getValue();
                }
            }
        }
        if (target == null) {
            plugin.messages().send(sender, "staff-not-found");
            return;
        }
        if (sender instanceof Player admin) {
            plugin.pins().startSet(admin, target, name);
        } else {
            // The console has no keypad, so the PIN is reset and created again on the next join.
            boolean reset = plugin.pins().reset(target);
            sender.sendMessage(plugin.messages().get(reset ? "admin-pin-reset" : "admin-pin-not-found")
                    .replace("{player}", name));
        }
    }

    private void announcement(CommandSender sender, String[] args) {
        String audience = args.length == 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        if (!audience.equals("global") && !audience.equals("staff")) {
            if (sender.hasPermission(Perms.ANNOUNCE_GLOBAL)) plugin.messages().send(sender, "help-announce-global");
            if (sender.hasPermission(Perms.ANNOUNCE_STAFF)) plugin.messages().send(sender, "help-announce-staff");
            return;
        }
        if (!allowed(sender, audience.equals("global") ? Perms.ANNOUNCE_GLOBAL : Perms.ANNOUNCE_STAFF)) return;
        if (sender instanceof Player player) plugin.announcements().start(player, audience);
        else plugin.messages().send(sender, "player-only");
    }

    /** /staffchat admin chat <enable|disable> <player> */
    private void adminChat(CommandSender sender, String[] args) {
        if (!allowed(sender, Perms.TOGGLE_OTHER)) return;
        boolean enable = args.length == 4 && args[2].equalsIgnoreCase("enable");
        if (args.length != 4 || !args[1].equalsIgnoreCase("chat")
                || (!enable && !args[2].equalsIgnoreCase("disable"))) {
            plugin.messages().send(sender, "help-admin-chat");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[3]);
        if (target == null) {
            plugin.messages().send(sender, "player-not-online");
            return;
        }
        if (!target.hasPermission(Perms.USE)) {
            plugin.messages().send(sender, "staff-not-found");
            return;
        }
        setToggled(target, enable);
        sender.sendMessage(plugin.messages().get(enable ? "admin-chat-enabled" : "admin-chat-disabled")
                .replace("{player}", target.getName()));
    }

    public void sendStaffMessage(Player sender, String message) {
        String format = plugin.getConfig().getString("staff-chat.format", "{prefix} &d{player} &8» &f{message}");
        String rank = RankProvider.rank(sender);
        String rendered = render(Placeholders.apply(sender, format.replace("{prefix}", plugin.getConfig().getString("prefix", ""))),
                rank, sender.getName(), message);
        String colored = ColorUtil.color(rendered);
        boolean requireToggle = plugin.getConfig().getBoolean("staff-chat.require-toggle-to-receive", true);
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (!target.hasPermission(Perms.USE) || !plugin.pins().isAuthenticated(target)) continue;
            if (requireToggle && !isToggled(target.getUniqueId())) continue;
            target.sendMessage(colored);
        }
        plugin.discordLog().chat(sender, message, true);
    }

    /** {message} is filled in last, so placeholders typed in a message stay as typed. */
    public static String render(String format, String rank, String player, String message) {
        if (rank.isEmpty()) format = format.replace("{rank} ", "");
        return format.replace("{rank}", rank).replace("{player}", player).replace("{message}", message);
    }

    /** Tab completion only offers what the sender is allowed to run. */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        String first = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        boolean global = sender.hasPermission(Perms.ANNOUNCE_GLOBAL);
        boolean staff = sender.hasPermission(Perms.ANNOUNCE_STAFF);
        if (args.length == 1) {
            if (sender.hasPermission(Perms.USE)) { options.add("toggle"); options.add("list"); }
            if (sender.hasPermission(Perms.PINCHANGE_OTHER)) options.add("pinchange");
            if (global || staff) options.add("announcement");
            if (sender.hasPermission(Perms.TOGGLE_OTHER)) options.add("admin");
            if (sender.hasPermission(Perms.RELOAD)) options.add("reload");
        } else if (args.length == 2 && first.equals("announcement")) {
            if (global) options.add("global");
            if (staff) options.add("staff");
        } else if (args.length == 2 && first.equals("pinchange") && sender.hasPermission(Perms.PINCHANGE_OTHER)) {
            options.addAll(plugin.staff().known().values());
        } else if (first.equals("admin") && sender.hasPermission(Perms.TOGGLE_OTHER)) {
            if (args.length == 2) options.add("chat");
            if (args.length == 3) { options.add("enable"); options.add("disable"); }
            if (args.length == 4) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.hasPermission(Perms.USE)) options.add(player.getName());
                }
            }
        }
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}
