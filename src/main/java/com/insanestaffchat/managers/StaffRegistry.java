package com.insanestaffchat.managers;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.entity.Player;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class StaffRegistry {
    private final InsaneStaffChat plugin;
    private final File file;
    private YamlConfiguration yaml;

    public StaffRegistry(InsaneStaffChat plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "staff-channels.yml");
        reload();
    }

    public synchronized void reload() {
        yaml = YamlConfiguration.loadConfiguration(file);
        if (!yaml.isConfigurationSection("staff")) yaml.createSection("staff");
    }

    public synchronized void registerIfEligible(Player player) {
        if (!player.hasPermission("staffchat.use")) return;
        String uuid = player.getUniqueId().toString();
        ConfigurationSection staff = yaml.getConfigurationSection("staff");
        String existingKey = null;
        for (String key : staff.getKeys(false)) {
            if (uuid.equals(staff.getString(key + ".uuid"))) {
                existingKey = key;
                break;
            }
        }
        if (existingKey == null) {
            String key = safeKey(player.getName());
            if (staff.contains(key)) key = key + "-" + uuid.substring(0, 8);
            staff.set(key + ".uuid", uuid);
            staff.set(key + ".name", player.getName());
            staff.set(key + ".chat-channel-id", "");
            staff.set(key + ".commands-channel-id", "");
            staff.set(key + ".discord-user-id", "");
            save();
        } else {
            // Entries made by older versions get the new field.
            if (!staff.contains(existingKey + ".discord-user-id")) {
                staff.set(existingKey + ".discord-user-id", "");
                save();
            }
            if (!player.getName().equals(yaml.getString("staff." + existingKey + ".name"))) {
                yaml.set("staff." + existingKey + ".name", player.getName());
                save();
            }
        }
    }

    /** Staff who have joined at least once: UUID to last seen name. */
    public synchronized Map<UUID, String> known() {
        Map<UUID, String> known = new LinkedHashMap<>();
        ConfigurationSection staff = yaml.getConfigurationSection("staff");
        for (String key : staff.getKeys(false)) {
            String uuid = staff.getString(key + ".uuid");
            String name = staff.getString(key + ".name");
            if (uuid == null || name == null) continue;
            try { known.put(UUID.fromString(uuid), name); }
            catch (IllegalArgumentException ignored) { /* hand-edited entry */ }
        }
        return known;
    }

    private String safeKey(String name) {
        return name.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    public synchronized String getChannelId(Player player, String type) {
        registerIfEligible(player);
        String uuid = player.getUniqueId().toString();
        ConfigurationSection staff = yaml.getConfigurationSection("staff");
        for (String key : staff.getKeys(false)) {
            if (uuid.equals(staff.getString(key + ".uuid"))) {
                return yaml.getString("staff." + key + "." + type, "");
            }
        }
        return "";
    }

    private void save() {
        try { yaml.save(file); }
        catch (IOException ex) { plugin.getLogger().severe("Could not save staff-channels.yml: " + ex.getMessage()); }
    }
}
