package com.tyct.lifetimeserverplugin.commands;

import org.bukkit.command.TabExecutor;

import com.tyct.lifetimeserverplugin.manager.PvpManager;
import com.tyct.lifetimeserverplugin.utils.MessageSender;

public class PvpCommand implements TabExecutor {
    private final PvpManager pvpManager;
    private final MessageSender ms = new MessageSender();

    public PvpCommand(PvpManager pvpManager) {
        this.pvpManager = pvpManager;
    }

    @Override
    public boolean onCommand(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command, String label, String[] args) {
        if (!(sender instanceof org.bukkit.entity.Player player)) {
            if (args.length > 0 && args[0].equalsIgnoreCase("list")) {
                ms.send(sender, "pvp.list-title", "&ePlayers opted in to PvP:");
                for (org.bukkit.entity.Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
                    boolean status = pvpManager.isPvpEnabled(p);
                    ms.send(sender, "pvp.list-entry", "&7- &f{name}", new java.util.HashMap<String, String>() {{
                        put("player", p.getName());
                        put("status", status ? "&aenabled" : "&cdisabled");
                    }});
                }
                return true;
            } else {
                sender.sendMessage("This command can only be used by players.");
            }
            return true;
        }
        
        if (args.length == 0) {
            boolean currentStatus = pvpManager.isPvpEnabled(player);
            ms.send(player, "pvp.status", "PVP is currently {status}&f for you.", new java.util.HashMap<String, String>() {{
                put("status", currentStatus ? "&aenabled" : "&cdisabled");
            }});
            return true;
        }

        if (args.length == 1) {
            String arg = args[0].toLowerCase();
            if (arg.equals("on")) {
                pvpManager.pvpEnable(player);
                return true;
            } else if (arg.equals("off")) {
                pvpManager.pvpDisable(player);
                return true;
            } else if (arg.equals("list")) {
                ms.send(player, "pvp.list-title", "&ePlayers opted in to PvP:");
                for (org.bukkit.entity.Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
                    boolean status = pvpManager.isPvpEnabled(p);
                    ms.send(player, "pvp.list-entry", "&7- &f{name}", new java.util.HashMap<String, String>() {{
                        put("player", p.getName());
                        put("status", status ? "&aenabled" : "&cdisabled");
                    }});
                }
                return true;
            } else if (arg.equals("status")) {
                boolean currentStatus = pvpManager.isPvpEnabled(player);
                ms.send(player, "pvp.status", "PVP is currently {status}&f for you.", new java.util.HashMap<String, String>() {{
                    put("status", currentStatus ? "&aenabled" : "&cdisabled");
                }});
                return true;
            }
        }

        return false;
    }

    @Override
    public java.util.List<String> onTabComplete(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command, String alias, String[] args) {
        return java.util.Arrays.asList("on", "off", "list", "status");
    }
    
}
