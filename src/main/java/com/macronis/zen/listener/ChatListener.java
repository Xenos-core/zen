package com.macronis.zen.listener;

import com.macronis.zen.ZenBaleBridge;
import com.macronis.zen.config.ConfigManager;
import com.macronis.zen.service.MessageQueue;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.List;

public class ChatListener implements Listener {

    private final ZenBaleBridge plugin;
    private final ConfigManager configManager;
    private final MessageQueue messageQueue;

    public ChatListener(ZenBaleBridge plugin) {
        this.plugin = plugin;
        this.configManager = plugin.getConfigManager();
        this.messageQueue = plugin.getMessageQueue();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!configManager.isMinecraftToBale()) return;
        if (!configManager.isValid()) return;

        Player player = event.getPlayer();
        String name = player.getName();
        List<String> ignored = configManager.getIgnoredPlayers();
        if (ignored.contains(name)) return;

        String message = event.getMessage();
        if (containsBannedWord(message)) return;

        String formatted = configManager.getMinecraftChatFormat()
                .replace("%player%", name)
                .replace("%message%", stripColor(message))
                .replace("%displayname%", player.getDisplayName());

        messageQueue.enqueue(name, formatted);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!configManager.isJoinLeaveEnabled()) return;
        if (!configManager.isMinecraftToBale()) return;

        String formatted = configManager.getJoinFormat()
                .replace("%player%", event.getPlayer().getName());
        messageQueue.enqueue("system", stripColor(formatted));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (!configManager.isJoinLeaveEnabled()) return;
        if (!configManager.isMinecraftToBale()) return;

        String formatted = configManager.getLeaveFormat()
                .replace("%player%", event.getPlayer().getName());
        messageQueue.enqueue("system", stripColor(formatted));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (!configManager.isDeathEnabled()) return;
        if (!configManager.isMinecraftToBale()) return;

        String death = event.getDeathMessage();
        if (death == null) return;
        messageQueue.enqueue("system", stripColor("☠ " + death));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (!configManager.isAdvancementEnabled()) return;
        if (!configManager.isMinecraftToBale()) return;

        String advancement = event.getAdvancement().getKey().getKey();
        messageQueue.enqueue("system",
                stripColor("🏆 " + event.getPlayer().getName() + " earned advancement [" + advancement + "]"));
    }

    private boolean containsBannedWord(String message) {
        String lower = message.toLowerCase();
        for (String word : configManager.getBannedWords()) {
            if (lower.contains(word.toLowerCase())) return true;
        }
        return false;
    }

    private String stripColor(String input) {
        if (input == null) return "";
        return input.replaceAll("§[0-9a-fk-or]", "")
                .replaceAll("&[0-9a-fk-or]", "");
    }
}