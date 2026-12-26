package com.insanestaffchat.listeners;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.List;
import java.util.Locale;

public class CommandLogger implements Listener {
    private final InsaneStaffChat plugin;

    public CommandLogger(InsaneStaffChat plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("staffchat.use")) return;
        plugin.staff().registerIfEligible(player);
        if (!plugin.getConfig().getBoolean("discord.enabled", false)
                || !plugin.getConfig().getBoolean("discord.command-logger.enabled", true)) return;

        String command = event.getMessage();
        if (isIgnored(command, plugin.getConfig().getStringList("discord.command-logger.ignored-command-roots"))) {
            return;
        }

        // "/sc <message>" is already logged as a staff chat message.
        if (!event.isCancelled() && isStaffChatMessage(command)) return;

        // One tick later, so the footer shows the state after a "/sc" toggle.
        // Logs attempts, including unknown and permission-denied commands.
        Bukkit.getScheduler().runTask(plugin, () -> plugin.discordLog()
                .command(player, command, plugin.staffChat().isToggled(player.getUniqueId())));
    }

    static boolean isStaffChatMessage(String command) {
        String[] words = normalize(command).split(" ");
        return words.length > 1 && (words[0].equals("sc") || words[0].equals("staffchat"))
                && !words[1].equals("reload");
    }

    /** True if the command must never reach Discord. */
    static boolean isIgnored(String command, List<String> ignored) {
        String normalized = normalize(command);
        // Always hidden, even if an older config.yml does not list it.
        if (matches(normalized, "pinchange")) return true;
        for (String entry : ignored) {
            String pattern = normalize(entry);
            if (!pattern.isEmpty() && matches(normalized, pattern)) return true;
        }
        return false;
    }

    private static boolean matches(String command, String pattern) {
        return command.equals(pattern) || command.startsWith(pattern + " ");
    }

    /** Lower case, single spaces, no leading slash and no "plugin:" prefix on the command name. */
    private static String normalize(String value) {
        String text = value.trim().toLowerCase(Locale.ROOT);
        if (text.startsWith("/")) text = text.substring(1);
        String[] words = text.trim().split("\\s+");
        words[0] = words[0].substring(words[0].lastIndexOf(':') + 1);
        return String.join(" ", words);
    }
}
