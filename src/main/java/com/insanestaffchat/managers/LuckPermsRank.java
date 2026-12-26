package com.insanestaffchat.managers;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.entity.Player;

final class LuckPermsRank {
    private LuckPermsRank() {}

    /** The LuckPerms prefix, or the primary group name if there is no prefix. */
    static String of(Player player) {
        User user = LuckPermsProvider.get().getPlayerAdapter(Player.class).getUser(player);
        String prefix = user.getCachedData().getMetaData().getPrefix();
        if (prefix != null && !prefix.isBlank()) return prefix.trim();
        String group = user.getPrimaryGroup();
        if (group.isEmpty()) return "";
        return Character.toUpperCase(group.charAt(0)) + group.substring(1);
    }
}
