package com.insanestaffchat.listeners;
import com.insanestaffchat.InsaneStaffChat;
import org.bukkit.Bukkit;
import org.bukkit.event.*;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.entity.Player;
public final class AnnouncementChatListener implements Listener {
 private final InsaneStaffChat plugin;
 public AnnouncementChatListener(InsaneStaffChat p){plugin=p;}
 // LOWEST, so the text is cancelled before staff chat or other plugins see it.
 @EventHandler(priority=EventPriority.LOWEST)
 public void chat(AsyncPlayerChatEvent e){
  Player p=e.getPlayer(); String message=e.getMessage();
  if(!plugin.announcements().hasActiveFlow(p)) return;
  e.setCancelled(true);
  Bukkit.getScheduler().runTask(plugin,()->plugin.announcements().handleChat(p,message));
 }
 @EventHandler
 public void quit(PlayerQuitEvent e){plugin.announcements().cancelFlow(e.getPlayer());}
}
