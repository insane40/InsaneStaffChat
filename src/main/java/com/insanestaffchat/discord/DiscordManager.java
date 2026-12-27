package com.insanestaffchat.discord;

import com.insanestaffchat.InsaneStaffChat;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;

public class DiscordManager {
    private final InsaneStaffChat plugin;
    private volatile JDA jda;

    public DiscordManager(InsaneStaffChat plugin) { this.plugin = plugin; }

    public synchronized void connect() {
        if (!plugin.getConfig().getBoolean("discord.enabled", false)) return;
        String token = plugin.getConfig().getString("discord.bot-token", "");
        if (token == null || token.isBlank() || token.equals("PUT_BOT_TOKEN_HERE")) {
            plugin.getLogger().warning("Discord is enabled but bot-token is not configured.");
            return;
        }
        try {
            jda = JDABuilder.createDefault(token).build();
            plugin.getLogger().info("Discord bot is starting asynchronously; sends will begin once it is connected.");
        } catch (Exception ex) {
            plugin.getLogger().severe("Discord connection failed: " + ex.getMessage());
            shutdown();
        }
    }

    public synchronized void reconnect() {
        shutdown();
        connect();
    }

    public synchronized void shutdown() {
        if (jda != null) {
            jda.shutdownNow();
            jda = null;
        }
    }

    public boolean isConnected() {
        return jda != null && jda.getStatus() == JDA.Status.CONNECTED;
    }

    public void sendEmbed(String channelId, MessageEmbed embed) {
        if (channelId == null || channelId.isBlank() || !isConnected()) return;
        TextChannel channel = jda.getTextChannelById(channelId.trim());
        if (channel == null) {
            plugin.getLogger().warning("Configured Discord text channel not found: " + channelId);
            return;
        }
        try {
            channel.sendMessageEmbeds(embed).queue(
                    success -> {},
                    error -> plugin.getLogger().warning("Could not send Discord message: " + error.getMessage()));
        } catch (RuntimeException e) {
            // JDA throws straight away when the bot lacks a permission in the channel.
            plugin.getLogger().warning("Could not send Discord message: " + e.getMessage());
        }
    }

    /** A plain message. The mention is shown but does not notify anyone. */
    public void sendText(String channelId, String text) {
        if (!isConnected()) return;
        TextChannel channel = jda.getTextChannelById(channelId.trim());
        if (channel == null) {
            plugin.getLogger().warning("Configured Discord text channel not found: " + channelId);
            return;
        }
        try {
            channel.sendMessage(text).setAllowedMentions(java.util.Collections.emptyList()).queue(
                    success -> {},
                    error -> plugin.getLogger().warning("Could not send Discord message: " + error.getMessage()));
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Could not send Discord message: " + e.getMessage());
        }
    }
}
