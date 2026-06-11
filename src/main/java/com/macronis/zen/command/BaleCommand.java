package com.macronis.zen.command;

import com.macronis.zen.ZenBaleBridge;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class BaleCommand implements CommandExecutor {

    private final ZenBaleBridge plugin;

    public BaleCommand(ZenBaleBridge plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("zen.bale")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§cUsage: /bale <message>");
            return true;
        }
        if (!plugin.getConfigManager().isMinecraftToBale()) {
            sender.sendMessage("§cMinecraft → Bale bridge is disabled in config.");
            return true;
        }
        if (!plugin.getConfigManager().isValid()) {
            sender.sendMessage("§cBale bot is not properly configured.");
            return true;
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) sb.append(" ");
            sb.append(args[i]);
        }
        String message = sb.toString();

        String name = sender instanceof Player ? sender.getName() : "Console";
        String formatted = plugin.getConfigManager().getMinecraftChatFormat()
                .replace("%player%", name)
                .replace("%message%", message)
                .replace("%displayname%", name);

        boolean enqueued = plugin.getMessageQueue().enqueue(name, formatted);
        if (enqueued) {
            sender.sendMessage("§a[Zen] Message sent to Bale.");
        } else {
            sender.sendMessage("§c[Zen] Failed to send message (queue full or rate-limited).");
        }
        return true;
    }
}