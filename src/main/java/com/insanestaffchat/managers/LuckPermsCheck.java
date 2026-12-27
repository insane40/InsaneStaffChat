package com.insanestaffchat.managers;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;

import java.util.UUID;

/** Permission check for offline players. Only call off the main thread, with LuckPerms installed. */
public final class LuckPermsCheck {
    private LuckPermsCheck() {}

    public static boolean has(UUID uuid, String permission) {
        User user = LuckPermsProvider.get().getUserManager().loadUser(uuid).join();
        return user.getCachedData().getPermissionData().checkPermission(permission).asBoolean();
    }
}
