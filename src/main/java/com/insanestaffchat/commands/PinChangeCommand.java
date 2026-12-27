package com.insanestaffchat.commands;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class PinChangeCommand implements CommandExecutor {
    private final InsaneStaffChat plugin;

    public PinChangeCommand(InsaneStaffChat plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!plugin.getConfig().getBoolean("ownpinchange", true)) {
            plugin.messages().send(player, "pin-own-disabled");
            return true;
        }
        if (args.length != 0) {
            plugin.messages().send(player, "pin-no-args");
            return true;
        }
        plugin.pins().startChange(player);
        return true;
    }
}
