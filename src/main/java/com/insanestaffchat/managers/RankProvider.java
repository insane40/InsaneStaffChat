package com.insanestaffchat.managers;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** The text shown for {rank}. Empty when LuckPerms is not installed. */
public final class RankProvider {
    private RankProvider() {}

    public static String rank(Player player) {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) return "";
        // Kept in its own class so LuckPerms classes only load when the plugin exists.
        return LuckPermsRank.of(player);
    }
}
