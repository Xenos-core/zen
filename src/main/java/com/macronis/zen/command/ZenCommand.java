package com.macronis.zen.command;

import com.macronis.zen.ZenBaleBridge;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public class ZenCommand implements CommandExecutor {

    private final ZenBaleBridge plugin;

    public ZenCommand(ZenBaleBridge plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                if (!sender.hasPermission("zen.admin")) {
                    sender.sendMessage("§cYou don't have permission to use this command.");
                    return true;
                }
                plugin.reloadPlugin();
                sender.sendMessage("§a[Zen] Configuration reloaded successfully.");
            }
            case "status" -> {
                sender.sendMessage("§6§l=== Zen Status ===");
                sender.sendMessage("§7Token: " + (plugin.getConfigManager().isValid() ? "§aConfigured" : "§cNot configured"));
                sender.sendMessage("§7Group ID: §f" + plugin.getConfigManager().getGroupId());
                sender.sendMessage("§7Queue size: §f" + plugin.getMessageQueue().getQueueSize());
                sender.sendMessage("§7MC → Bale: " + bool(plugin.getConfigManager().isMinecraftToBale()));
                sender.sendMessage("§7Bale → MC: " + bool(plugin.getConfigManager().isBaleToMinecraft()));
            }
            case "info" -> {
                sender.sendMessage("§6§l=== Zen ===");
                sender.sendMessage("§7Author: §fMacronis");
                sender.sendMessage("§7Version: §f1.0.0");
                sender.sendMessage("§7Bridges Minecraft ↔ Bale messenger");
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6§l=== Zen Commands ===");
        sender.sendMessage("§e/zen reload §7- Reload configuration");
        sender.sendMessage("§e/zen status §7- Show bridge status");
        sender.sendMessage("§e/zen info §7- Show plugin info");
        sender.sendMessage("§e/bale <message> §7- Send message to Bale group");
    }

    private String bool(boolean b) {
        return b ? "§aenabled" : "§cdisabled";
    }
}