package com.insanestaffchat.managers;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.command.CommandSender;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class MessageManager {
    private final InsaneStaffChat plugin;
    private YamlConfiguration messages;

    public MessageManager(InsaneStaffChat plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        messages = YamlConfiguration.loadConfiguration(file);
        // Keys missing from an older messages.yml fall back to the copy inside the jar.
        InputStream bundled = plugin.getResource("messages.yml");
        if (bundled != null) {
            try (Reader reader = new InputStreamReader(bundled, StandardCharsets.UTF_8)) {
                messages.setDefaults(YamlConfiguration.loadConfiguration(reader));
            } catch (IOException ex) {
                plugin.getLogger().warning("Could not read default messages: " + ex.getMessage());
            }
        }
    }

    public String get(String key) {
        String value = messages.getString("messages." + key);
        if (value == null) value = "&cMissing message: " + key;
        return ColorUtil.color(value.replace("{prefix}", plugin.getConfig().getString("prefix", "")));
    }

    /** The text as written, for Discord. */
    public String raw(String key) {
        String value = messages.getString("messages." + key);
        return value == null ? "" : value;
    }

    public void send(CommandSender sender, String key) {
        sender.sendMessage(get(key));
    }

    public void sendList(CommandSender sender, String key) {
        List<String> lines = messages.getStringList("messages." + key);
        for (String line : lines) sender.sendMessage(ColorUtil.color(line.replace("{prefix}", plugin.getConfig().getString("prefix", ""))));
    }
}
