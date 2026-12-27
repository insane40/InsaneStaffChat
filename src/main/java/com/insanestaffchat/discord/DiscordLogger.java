package com.insanestaffchat.discord;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.managers.ColorUtil;
import com.insanestaffchat.managers.RankProvider;
import net.dv8tion.jda.api.EmbedBuilder;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Builds the embeds described in discord-format.yml. Call from the main thread. */
public final class DiscordLogger {
    private static final Pattern TOKEN = Pattern.compile("\\{(\\w+)}");

    private final InsaneStaffChat plugin;
    private YamlConfiguration format;

    public DiscordLogger(InsaneStaffChat plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        format = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "discord-format.yml"));
        InputStream bundled = plugin.getResource("discord-format.yml");
        if (bundled == null) return;
        try (Reader reader = new InputStreamReader(bundled, StandardCharsets.UTF_8)) {
            format.setDefaults(YamlConfiguration.loadConfiguration(reader));
        } catch (IOException e) {
            plugin.getLogger().warning("Could not read default Discord format: " + e.getMessage());
        }
    }

    public void chat(Player player, String message, boolean staffChat) {
        if (!plugin.getConfig().getBoolean("discord.enabled", false)) return;
        String channel = plugin.staff().getChannelId(player, "chat-channel-id");
        if (channel == null || channel.isBlank()) return;

        String clean = net.md_5.bungee.api.ChatColor.stripColor(ColorUtil.color(message));
        Map<String, String> markdown = values(player);
        markdown.put("message", escape(clean));
        Map<String, String> plain = plainValues(player);
        plain.put("message", clean);

        send(channel, "chat.color", staffChat ? "chat.staff" : "chat.global", markdown, plain, false);
    }

    /** Join and leave notices go to the staff member's own chat channel. */
    public void presence(Player player, boolean joined) {
        if (!plugin.getConfig().getBoolean("discord.enabled", false)
                || !plugin.getConfig().getBoolean("discord.join-leave", true)) return;
        String channel = plugin.staff().getChannelId(player, "chat-channel-id");
        if (channel == null || channel.isBlank()) return;

        String name = escape(player.getName());
        String id = plugin.staff().getChannelId(player, "discord-user-id");
        String text = fill(plugin.messages().raw(joined ? "discord-staff-join" : "discord-staff-leave"),
                Map.of("player", name, "discord_user", mention(id, name)));
        if (!text.isBlank()) plugin.discord().sendText(channel, text);
    }

    public void command(Player player, String command, boolean staffChatOn) {
        String channel = plugin.staff().getChannelId(player, "commands-channel-id");
        if (channel == null || channel.isBlank()) return;

        String state = text(staffChatOn ? "command.staffchat-enabled" : "command.staffchat-disabled");
        Map<String, String> markdown = values(player);
        // A backtick would end the code block around the command.
        markdown.put("command", command.replace('`', 'ˋ'));
        markdown.put("staffchat", state);
        Map<String, String> plain = plainValues(player);
        plain.put("command", command);
        plain.put("staffchat", state);

        boolean timestamp = plugin.getConfig().getBoolean("discord.command-logger.log-timestamp", true);
        send(channel, "command.color", "command", markdown, plain, timestamp);
    }

    /** Values for the title and description, where Discord renders markdown. */
    private Map<String, String> values(Player player) {
        Map<String, String> values = plainValues(player);
        String id = plugin.staff().getChannelId(player, "discord-user-id");
        values.put("player", escape(player.getName()));
        values.put("rank", escape(values.get("rank")));
        values.put("discord_user", mention(id, escape(player.getName())));
        return values;
    }

    /** Values for the footer, which is shown as plain text. */
    private Map<String, String> plainValues(Player player) {
        Map<String, String> values = new HashMap<>();
        values.put("player", player.getName());
        values.put("discord_user", player.getName());
        values.put("arrow", text("arrow"));
        values.put("rank", net.md_5.bungee.api.ChatColor.stripColor(ColorUtil.color(RankProvider.rank(player))));
        return values;
    }

    private void send(String channel, String colorPath, String section,
                      Map<String, String> markdown, Map<String, String> plain, boolean timestamp) {
        String title = cut(fill(text(section + ".title"), markdown), 256);
        String description = cut(fill(text(section + ".description"), markdown), 4000);
        String footer = cut(fill(text(section + ".footer"), plain), 2000);
        if (title.isBlank() && description.isBlank() && footer.isBlank()) return;

        EmbedBuilder embed = new EmbedBuilder().setColor(color(text(colorPath)));
        if (!title.isBlank()) embed.setTitle(title);
        if (!description.isBlank()) embed.setDescription(description);
        if (!footer.isBlank()) embed.setFooter(footer);
        if (timestamp) embed.setTimestamp(Instant.now());
        plugin.discord().sendEmbed(channel, embed.build());
    }

    private String text(String path) {
        String value = format.getString(path);
        return value == null ? "" : value;
    }

    /** One pass, so placeholders typed by a player are never expanded. */
    static String fill(String template, Map<String, String> values) {
        Matcher matcher = TOKEN.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? matcher.group() : value));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    static String escape(String value) {
        return value.replaceAll("([\\\\*_~`|\\[\\]<>])", "\\\\$1");
    }

    static String mention(String id, String fallback) {
        String trimmed = id == null ? "" : id.trim();
        return trimmed.matches("\\d{15,22}") ? "<@" + trimmed + ">" : fallback;
    }

    static int color(String hex) {
        try { return Integer.parseInt(hex.replace("#", "").trim(), 16) & 0xFFFFFF; }
        catch (NumberFormatException e) { return 0x0A7CFF; }
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
