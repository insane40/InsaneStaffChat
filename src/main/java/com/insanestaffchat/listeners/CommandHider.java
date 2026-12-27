package com.insanestaffchat.listeners;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;

/** Hides /pinchange from players who cannot use it. Other commands are hidden by their permission. */
public final class CommandHider implements Listener {
    private final InsaneStaffChat plugin;

    public CommandHider(InsaneStaffChat plugin) { this.plugin = plugin; }

    @EventHandler
    public void send(PlayerCommandSendEvent event) {
        if (plugin.getConfig().getBoolean("ownpinchange", true)
                && plugin.pins().hasPin(event.getPlayer().getUniqueId())) return;
        event.getCommands().remove("pinchange");
        event.getCommands().remove("insanestaffchat:pinchange");
    }
}
