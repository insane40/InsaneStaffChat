package com.insanestaffchat.managers;

import org.bukkit.command.CommandSender;

import java.util.List;

public final class Perms {
    private Perms() {}

    public static final String USE = "staffchat.use";
    public static final String PINCHANGE_OTHER = "staffchat.pinchange.other";
    public static final String ANNOUNCE_GLOBAL = "staffchat.announcement.global";
    public static final String ANNOUNCE_STAFF = "staffchat.announcement.staff";
    public static final String RELOAD = "staffchat.reload";
    public static final String TOGGLE_OTHER = "staffchatadmin.toggleother";

    private static final List<String> ALL =
            List.of(USE, PINCHANGE_OTHER, ANNOUNCE_GLOBAL, ANNOUNCE_STAFF, RELOAD, TOGGLE_OTHER);

    /** True for anyone with any power in this plugin. These accounts need a PIN. */
    public static boolean any(CommandSender sender) { return ALL.stream().anyMatch(sender::hasPermission); }
}
