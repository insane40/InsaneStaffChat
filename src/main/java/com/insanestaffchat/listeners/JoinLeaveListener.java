package com.insanestaffchat.listeners;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.commands.StaffChatCommand;
import com.insanestaffchat.managers.ColorUtil;
import com.insanestaffchat.managers.Perms;
import com.insanestaffchat.managers.Placeholders;
import com.insanestaffchat.managers.RankProvider;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Staff join and leave notices and join commands. Nothing happens until the PIN is verified. */
public final class JoinLeaveListener implements Listener {
    private final InsaneStaffChat plugin;
    private final Set<UUID> waiting = new HashSet<>();
    private final Set<UUID> announced = new HashSet<>();

    public JoinLeaveListener(InsaneStaffChat plugin) { this.plugin = plugin; }

    private boolean enabled() { return plugin.getConfig().getBoolean("staff-join-leave.enabled", true); }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        if (event.getPlayer().hasPermission(Perms.USE)) waiting.add(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        waiting.remove(player.getUniqueId());
        // No leave notice for someone who never got past the PIN.
        if (!announced.remove(player.getUniqueId())) return;
        plugin.discordLog().presence(player, false);
        if (enabled()) announce(player, "staff-leave");
    }

    /** Called twice a second. */
    public void runDueCommands() {
        for (UUID id : new ArrayList<>(waiting)) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && !plugin.pins().isAuthenticated(player)) continue;
            waiting.remove(id);
            if (player == null) continue;
            announced.add(id);
            plugin.discordLog().presence(player, true);
            if (!enabled()) continue;
            announce(player, "staff-join");
            if (!plugin.getConfig().getBoolean("staff-join-leave.join-commands-enabled", true)) continue;
            for (String line : plugin.getConfig().getStringList("staff-join-leave.join-commands")) {
                run(player, line);
            }
        }
    }

    private void announce(Player subject, String messageKey) {
        String template = Placeholders.apply(subject, plugin.messages().get(messageKey));
        // Coloured again because the rank and placeholders can carry colour codes.
        String text = ColorUtil.color(
                StaffChatCommand.render(template, RankProvider.rank(subject), subject.getName(), ""));
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.getUniqueId().equals(subject.getUniqueId())) continue;
            if (target.hasPermission(Perms.USE) && plugin.pins().isAuthenticated(target)) target.sendMessage(text);
        }
    }

    private void run(Player player, String line) {
        Action action = parse(line, player.getName());
        if (action.command().isBlank()) return;
        try {
            if (action.asPlayer()) player.performCommand(action.command());
            else Bukkit.dispatchCommand(Bukkit.getConsoleSender(), action.command());
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Join command failed: " + action.command() + " (" + e.getMessage() + ")");
        }
    }

    record Action(boolean asPlayer, String command) {}

    /** "player: fly" runs as the player; "console: ..." or no prefix runs from the console. */
    static Action parse(String line, String playerName) {
        String command = line.trim();
        boolean asPlayer = command.regionMatches(true, 0, "player:", 0, 7);
        if (asPlayer) command = command.substring(7);
        else if (command.regionMatches(true, 0, "console:", 0, 8)) command = command.substring(8);
        command = command.trim();
        if (command.startsWith("/")) command = command.substring(1);
        return new Action(asPlayer, command.replace("{player}", playerName));
    }
}
