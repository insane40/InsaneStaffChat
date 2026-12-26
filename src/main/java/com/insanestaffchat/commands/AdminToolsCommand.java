package com.insanestaffchat.commands;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.managers.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class AdminToolsCommand implements CommandExecutor, TabCompleter {
    private final InsaneStaffChat plugin;
    private final Map<UUID,Flow> flows=new ConcurrentHashMap<>();
    private static final class Flow {String audience;String title="",subtitle="",bar="",chat="";int step=0;}
    public AdminToolsCommand(InsaneStaffChat plugin){this.plugin=plugin;}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!sender.hasPermission("staffchat.admin")){plugin.messages().send(sender,"no-permission");return true;}
        if(args.length==0){plugin.messages().sendList(sender,"admin-help");return true;}
        if(args[0].equalsIgnoreCase("pin")){if(args.length==3&&args[1].equalsIgnoreCase("reset")){if(plugin.pins().reset(args[2]))sender.sendMessage(plugin.messages().get("admin-pin-reset").replace("{player}",args[2]));else sender.sendMessage(plugin.messages().get("admin-pin-not-found"));}else sender.sendMessage("/adminpin reset <playername>");return true;}
        if(args[0].equalsIgnoreCase("staffchat")){if(args.length>1&&args[1].equalsIgnoreCase("reload")){plugin.reloadPlugin();plugin.messages().send(sender,"reload");}else plugin.messages().sendList(sender,"admin-help");return true;}
        if(args[0].equalsIgnoreCase("announcement")){if(!(sender instanceof Player p)){plugin.messages().send(sender,"player-only");return true;}if(args.length!=2||(!args[1].equalsIgnoreCase("global")&&!args[1].equalsIgnoreCase("staff"))){sender.sendMessage("/admin announcement <global|staff>");return true;}Flow f=new Flow();f.audience=args[1].toLowerCase(Locale.ROOT);flows.put(p.getUniqueId(),f);p.sendMessage(plugin.messages().get("announcement-title-prompt"));return true;}
        plugin.messages().sendList(sender,"admin-help");return true;
    }
    public void cancelFlow(Player p){flows.remove(p.getUniqueId());}
    public boolean hasActiveFlow(Player p){return flows.containsKey(p.getUniqueId());}
    public boolean handleChat(Player p,String message){Flow f=flows.get(p.getUniqueId());if(f==null)return false;if(message.equalsIgnoreCase("cancel")){flows.remove(p.getUniqueId());p.sendMessage(plugin.messages().get("announcement-cancelled"));return true;}switch(f.step){case 0:f.title=none(message);p.sendMessage(plugin.messages().get("announcement-subtitle-prompt"));break;case 1:f.subtitle=none(message);p.sendMessage(plugin.messages().get("announcement-actionbar-prompt"));break;case 2:f.bar=none(message);p.sendMessage(plugin.messages().get("announcement-chat-prompt"));break;case 3:f.chat=none(message);flows.remove(p.getUniqueId());broadcast(f);p.sendMessage(plugin.messages().get("announcement-sent"));return true;}f.step++;return true;}
    private String none(String s){return s.equalsIgnoreCase("none")?"":s;}
    private void broadcast(Flow f){for(Player target:Bukkit.getOnlinePlayers()){if(f.audience.equals("staff")&&(!target.hasPermission("staffchat.use")||!plugin.pins().isAuthenticated(target)))continue;if(!f.title.isEmpty()||!f.subtitle.isEmpty())target.sendTitle(ColorUtil.color(f.title),ColorUtil.color(f.subtitle),10,70,20);if(!f.bar.isEmpty())target.sendActionBar(ColorUtil.color(f.bar));if(!f.chat.isEmpty())target.sendMessage(ColorUtil.color(f.chat));}}
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){if(args.length==1)return List.of("announcement","pin","staffchat");if(args.length==2&&args[0].equalsIgnoreCase("announcement"))return List.of("global","staff");if(args.length==2&&args[0].equalsIgnoreCase("pin"))return List.of("reset");if(args.length==2&&args[0].equalsIgnoreCase("staffchat"))return List.of("reload","help");return Collections.emptyList();}
}
