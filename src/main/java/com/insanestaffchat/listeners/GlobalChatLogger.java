package com.insanestaffchat.listeners;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/** Sends staff members' public chat to Discord. Staff chat messages are cancelled before this runs. */
public final class GlobalChatLogger implements Listener {
    private final InsaneStaffChat plugin;

    public GlobalChatLogger(InsaneStaffChat plugin) { this.plugin = plugin; }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("staffchat.use")) return;
        String message = event.getMessage();
        Bukkit.getScheduler().runTask(plugin, () -> plugin.discordLog().chat(player, message, false));
    }
}
