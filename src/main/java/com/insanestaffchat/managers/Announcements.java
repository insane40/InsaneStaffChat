package com.insanestaffchat.managers;

import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** The step-by-step announcement typed in chat. */
public final class Announcements {
    private static final class Flow {
        String audience;
        String title = "", subtitle = "", bar = "", chat = "";
        int step;
    }

    private final InsaneStaffChat plugin;
    private final Map<UUID, Flow> flows = new ConcurrentHashMap<>();

    public Announcements(InsaneStaffChat plugin) { this.plugin = plugin; }

    public void start(Player player, String audience) {
        Flow flow = new Flow();
        flow.audience = audience;
        flows.put(player.getUniqueId(), flow);
        player.sendMessage(plugin.messages().get("announcement-title-prompt"));
    }

    public void cancelFlow(Player player) { flows.remove(player.getUniqueId()); }

    public boolean hasActiveFlow(Player player) { return flows.containsKey(player.getUniqueId()); }

    public void handleChat(Player player, String message) {
        Flow flow = flows.get(player.getUniqueId());
        if (flow == null) return;
        if (message.equalsIgnoreCase("cancel")) {
            flows.remove(player.getUniqueId());
            player.sendMessage(plugin.messages().get("announcement-cancelled"));
            return;
        }
        String text = message.equalsIgnoreCase("none") ? "" : message;
        switch (flow.step++) {
            case 0 -> { flow.title = text; player.sendMessage(plugin.messages().get("announcement-subtitle-prompt")); }
            case 1 -> { flow.subtitle = text; player.sendMessage(plugin.messages().get("announcement-actionbar-prompt")); }
            case 2 -> { flow.bar = text; player.sendMessage(plugin.messages().get("announcement-chat-prompt")); }
            default -> {
                flow.chat = text;
                flows.remove(player.getUniqueId());
                broadcast(flow);
                player.sendMessage(plugin.messages().get("announcement-sent"));
            }
        }
    }

    private void broadcast(Flow flow) {
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (flow.audience.equals("staff")
                    && (!target.hasPermission(Perms.USE) || !plugin.pins().isAuthenticated(target))) continue;
            if (!flow.title.isEmpty() || !flow.subtitle.isEmpty()) {
                target.sendTitle(ColorUtil.color(flow.title), ColorUtil.color(flow.subtitle), 10, 70, 20);
            }
            if (!flow.bar.isEmpty()) target.sendActionBar(ColorUtil.color(flow.bar));
            if (!flow.chat.isEmpty()) target.sendMessage(ColorUtil.color(flow.chat));
        }
    }
}
