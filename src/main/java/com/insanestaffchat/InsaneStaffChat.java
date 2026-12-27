package com.insanestaffchat;

import com.insanestaffchat.discord.DiscordLogger;
import com.insanestaffchat.discord.DiscordManager;
import com.insanestaffchat.listeners.GlobalChatLogger;
import com.insanestaffchat.listeners.JoinLeaveListener;
import com.insanestaffchat.listeners.ChatListener;
import com.insanestaffchat.listeners.CommandLogger;
import com.insanestaffchat.managers.MessageManager;
import com.insanestaffchat.managers.StaffRegistry;
import com.insanestaffchat.commands.StaffChatCommand;
import com.insanestaffchat.commands.StaffListCommand;
import com.insanestaffchat.listeners.CommandHider;
import com.insanestaffchat.managers.Announcements;
import com.insanestaffchat.commands.PinChangeCommand;
import com.insanestaffchat.listeners.AnnouncementChatListener;
import com.insanestaffchat.security.PinRestrictions;
import com.insanestaffchat.security.PinSecurity;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public final class InsaneStaffChat extends JavaPlugin {
    private MessageManager messageManager;
    private StaffRegistry staffRegistry;
    private DiscordManager discordManager;
    private DiscordLogger discordLog;
    private StaffChatCommand staffChat;
    private PinSecurity pins;
    private Announcements announcements;
    private StaffListCommand staffList;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResourceIfMissing("messages.yml");
        saveResourceIfMissing("staff-channels.yml");
        saveResourceIfMissing("keypad.yml");
        saveResourceIfMissing("discord-format.yml");
        if (!getDataFolder().toPath().resolve("data").toFile().exists()) {
            getDataFolder().toPath().resolve("data").toFile().mkdirs();
        }

        messageManager = new MessageManager(this);
        staffRegistry = new StaffRegistry(this);
        discordManager = new DiscordManager(this);
        discordLog = new DiscordLogger(this);
        pins = new PinSecurity(this);
        announcements = new Announcements(this);
        staffList = new StaffListCommand(this);

        StaffChatCommand command = new StaffChatCommand(this);
        staffChat = command;
        getCommand("staffchat").setExecutor(command);
        getCommand("staffchat").setTabCompleter(command);
        getCommand("staff").setExecutor(staffList);
        getCommand("staff").setTabCompleter(staffList);
        getCommand("pinchange").setExecutor(new PinChangeCommand(this));

        Bukkit.getPluginManager().registerEvents(new ChatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CommandLogger(this), this);
        Bukkit.getPluginManager().registerEvents(new GlobalChatLogger(this), this);
        JoinLeaveListener joinLeave = new JoinLeaveListener(this);
        Bukkit.getPluginManager().registerEvents(joinLeave, this);
        Bukkit.getScheduler().runTaskTimer(this, joinLeave::runDueCommands, 10L, 10L);
        Bukkit.getPluginManager().registerEvents(new CommandHider(this), this);
        Bukkit.getPluginManager().registerEvents(pins, this);
        Bukkit.getPluginManager().registerEvents(new PinRestrictions(this), this);
        Bukkit.getPluginManager().registerEvents(new AnnouncementChatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onJoin(PlayerJoinEvent event) {
                staffRegistry.registerIfEligible(event.getPlayer());
                Player joined = event.getPlayer();
                Bukkit.getScheduler().runTaskLater(InsaneStaffChat.this, () -> pins.prompt(joined), 2L);
            }
        }, this);

        for (Player player : Bukkit.getOnlinePlayers()) {
            staffRegistry.registerIfEligible(player);
        }
        // Also catches staff promoted while online, and players already online after a /reload.
        Bukkit.getScheduler().runTaskTimer(this, () -> Bukkit.getOnlinePlayers().forEach(pins::prompt), 20L, 20L);
        discordManager.connect();
        getLogger().info("\u001B[95m  ___                 _   _  _____ _        __  __\u001B[0m");
        getLogger().info("\u001B[95m |_ _|_ __  ___  __ _|_ _| ||_   _| |_ __ _|  \\/  |\u001B[0m");
        getLogger().info("\u001B[95m  | || '_ \\/ __|/ _` || || __|| | | __/ _` | |\\/| |\u001B[0m");
        getLogger().info("\u001B[95m  | || | | \\__ \\ (_| || || |_ | | | || (_| | |  | |\u001B[0m");
        getLogger().info("\u001B[95m |___|_| |_|___/\\__,_|___|\\__||_|  \\__\\__,_|_|  |_|\u001B[0m");
        getLogger().info("InsaneStaffChat v2.0.0 | InsaneDevelopment | Enabled");
    }

    @Override
    public void onDisable() {
        if (pins != null) pins.shutdown();
        if (discordManager != null) discordManager.shutdown();
    }

    private void saveResourceIfMissing(String name) {
        File file = new File(getDataFolder(), name);
        if (!file.exists()) saveResource(name, false);
    }

    public void reloadPlugin() {
        reloadConfig();
        messageManager.reload();
        staffRegistry.reload();
        discordLog.reload();
        discordManager.reconnect();
        for (Player player : Bukkit.getOnlinePlayers()) {
            staffRegistry.registerIfEligible(player);
            player.updateCommands();
        }
    }

    public MessageManager messages() { return messageManager; }
    public StaffRegistry staff() { return staffRegistry; }
    public DiscordManager discord() { return discordManager; }
    public DiscordLogger discordLog() { return discordLog; }
    public StaffChatCommand staffChat() { return staffChat; }
    public PinSecurity pins() { return pins; }
    public Announcements announcements() { return announcements; }
    public StaffListCommand staffList() { return staffList; }
}
