package com.insanestaffchat.managers;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** %placeholders% from other plugins (tags and so on). Does nothing without PlaceholderAPI. */
public final class Placeholders {
    private Placeholders() {}

    public static String apply(Player player, String text) {
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) return text;
        // Kept in its own class so PlaceholderAPI classes only load when the plugin exists.
        return PlaceholderHook.apply(player, text);
    }
}
