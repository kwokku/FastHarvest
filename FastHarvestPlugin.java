package com.fastharvest;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class FastHarvestPlugin extends JavaPlugin implements TabCompleter {

    private final Set<UUID> disabledPlayers = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(new HarvestListener(this), this);

        PluginCommand cmd = getCommand("fh");
        if (cmd != null) {
            cmd.setTabCompleter(this);
        }

        getLogger().info("FastHarvest v" + getDescription().getVersion() + " da bat thanh cong!");
    }

    public boolean isPlayerEnabled(UUID uuid) {
        return !disabledPlayers.contains(uuid);
    }

    private String msg(String path, String def) {
        String raw = getConfig().getString("messages." + path, def);
        return ChatColor.translateAlternateColorCodes('&', raw != null ? raw : def);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(msg("usage", "&eDung: &f/fh toggle &7| &f/fh reload"));
            return true;
        }

        if (args[0].equalsIgnoreCase("toggle")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(msg("player-only", "&cLenh nay chi danh cho nguoi choi."));
                return true;
            }
            UUID id = player.getUniqueId();
            if (disabledPlayers.remove(id)) {
                player.sendMessage(msg("enabled", "&a[FastHarvest] &fDa &aBAT &fche do chat cay & dao quang nhanh."));
            } else {
                disabledPlayers.add(id);
                player.sendMessage(msg("disabled", "&c[FastHarvest] &fDa &cTAT &fche do chat cay & dao quang nhanh."));
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("fastharvest.admin")) {
                sender.sendMessage(msg("no-permission", "&cBan khong co quyen dung lenh nay."));
                return true;
            }
            reloadConfig();
            sender.sendMessage(msg("reloaded", "&a[FastHarvest] &fDa tai lai file cau hinh!"));
            return true;
        }

        sender.sendMessage(msg("usage", "&eDung: &f/fh toggle &7| &f/fh reload"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            String prefix = args[0].toLowerCase();
            if ("toggle".startsWith(prefix)) {
                options.add("toggle");
            }
            if (sender.hasPermission("fastharvest.admin") && "reload".startsWith(prefix)) {
                options.add("reload");
            }
            return options;
        }
        return Collections.emptyList();
    }
}
