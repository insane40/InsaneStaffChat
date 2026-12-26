package com.insanestaffchat.listeners;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.commands.StaffChatCommand;
import com.insanestaffchat.managers.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class ChatListener implements Listener {
    private final InsaneStaffChat plugin;
    private final StaffChatCommand commandHandler;

    public ChatListener(InsaneStaffChat plugin) {
        this.plugin = plugin;
        // Command executor is shared by both aliases.
        this.commandHandler = (StaffChatCommand) plugin.getCommand("sc").getExecutor();
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("staffchat.use") || !commandHandler.isToggled(player.getUniqueId())) return;
        event.setCancelled(true);
        String message = event.getMessage();
        Bukkit.getScheduler().runTask(plugin, () -> commandHandler.sendStaffMessage(player, message));
    }
}
