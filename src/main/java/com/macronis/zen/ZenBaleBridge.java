package com.macronis.zen;

import com.macronis.zen.bale.BaleClient;
import com.macronis.zen.bale.BaleMessage;
import com.macronis.zen.bale.BaleUpdate;
import com.macronis.zen.command.BaleCommand;
import com.macronis.zen.command.ZenCommand;
import com.macronis.zen.config.ConfigManager;
import com.macronis.zen.listener.ChatListener;
import com.macronis.zen.service.MessageQueue;
import com.macronis.zen.service.RateLimiter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public class ZenBaleBridge extends JavaPlugin {

    private ConfigManager configManager;
    private BaleClient baleClient;
    private MessageQueue messageQueue;
    private RateLimiter rateLimiter;
    private final AtomicBoolean pollingActive = new AtomicBoolean(false);
    private Thread pollThread;
    private final List<String> processedUpdateIds = new CopyOnWriteArrayList<>();

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        configManager.loadConfig();

        if (!configManager.isValid()) {
            getLogger().warning("=".repeat(60));
            getLogger().warning("Bale bot token or group ID is not configured!");
            getLogger().warning("Please edit plugins/Zen/config.yml and set:");
            getLogger().warning("  bale.token: YOUR_BALE_BOT_TOKEN");
            getLogger().warning("  bale.group-id: YOUR_GROUP_ID");
            getLogger().warning("Plugin will load but bridge will be disabled.");
            getLogger().warning("=".repeat(60));
        } else {
            getLogger().info("Bale bot token configured. Group ID: " + configManager.getGroupId());
        }

        baleClient = new BaleClient(
                configManager.getToken(),
                configManager.getApiBase(),
                configManager.getTimeout()
        );

        rateLimiter = new RateLimiter(
                configManager.getMessagesPerMinute(),
                configManager.getBurst()
        );

        messageQueue = new MessageQueue(this, baleClient, configManager, rateLimiter);
        messageQueue.start();

        Bukkit.getPluginManager().registerEvents(new ChatListener(this), this);

        ZenCommand zenCommand = new ZenCommand(this);
        BaleCommand baleCommand = new BaleCommand(this);
        getCommand("zen").setExecutor(zenCommand);
        getCommand("bale").setExecutor(baleCommand);

        if (configManager.isValid() && configManager.isBaleToMinecraft()) {
            startPolling();
        }

        getLogger().info("Zen v" + getDescription().getVersion() + " by Macronis enabled");
    }

    @Override
    public void onDisable() {
        stopPolling();
        if (messageQueue != null) messageQueue.stop();
        if (rateLimiter != null) rateLimiter.shutdown();
        getLogger().info("Zen disabled");
    }

    public void reloadPlugin() {
        stopPolling();
        configManager.reloadConfig();

        baleClient = new BaleClient(
                configManager.getToken(),
                configManager.getApiBase(),
                configManager.getTimeout()
        );

        rateLimiter.shutdown();
        rateLimiter = new RateLimiter(
                configManager.getMessagesPerMinute(),
                configManager.getBurst()
        );

        if (messageQueue != null) messageQueue.stop();
        messageQueue = new MessageQueue(this, baleClient, configManager, rateLimiter);
        messageQueue.start();

        if (configManager.isValid() && configManager.isBaleToMinecraft()) {
            startPolling();
        }
        getLogger().info("Configuration reloaded");
    }

    private void startPolling() {
        if (!pollingActive.compareAndSet(false, true)) return;
        pollThread = new Thread(this::pollLoop, "Zen-Bale-Poller");
        pollThread.setDaemon(true);
        pollThread.start();
    }

    private void stopPolling() {
        if (!pollingActive.compareAndSet(true, false)) return;
        if (pollThread != null) {
            pollThread.interrupt();
            pollThread = null;
        }
    }

    private void pollLoop() {
        long consecutiveErrors = 0;
        long lastSuccessfulPoll = System.currentTimeMillis();
        long startupTime = System.currentTimeMillis() / 1000;

        while (pollingActive.get() && !Thread.currentThread().isInterrupted()) {
            try {
                long offset = baleClient.getLastUpdateId() + 1;
                String response = baleClient.getUpdates(offset, configManager.getPollInterval());

                if (response == null) {
                    handlePollingError("Null response from Bale API", consecutiveErrors);
                    consecutiveErrors++;
                    continue;
                }

                if (response.startsWith("HTTP ") || response.startsWith("IO_ERROR")) {
                    handlePollingError(response, consecutiveErrors);
                    consecutiveErrors++;
                    continue;
                }

                consecutiveErrors = 0;
                lastSuccessfulPoll = System.currentTimeMillis();

                List<BaleMessage> messages = BaleUpdate.parse(response);
                for (BaleMessage msg : messages) {
                    if (msg.getTimestamp() < startupTime) continue;
                    if (msg.getUpdateId() <= baleClient.getLastUpdateId()) continue;
                    if (processedUpdateIds.contains(String.valueOf(msg.getUpdateId()))) continue;
                    processedUpdateIds.add(String.valueOf(msg.getUpdateId()));
                    if (processedUpdateIds.size() > 1000) {
                        processedUpdateIds.subList(0, 500).clear();
                    }

                    baleClient.setLastUpdateId(msg.getUpdateId());
                    handleIncomingMessage(msg);
                }
            } catch (Exception e) {
                handlePollingError("Exception in poll loop: " + e.getMessage(), consecutiveErrors);
                consecutiveErrors++;
            }
        }
    }

    private void handlePollingError(String error, long consecutiveErrors) {
        long backoffMs;
        if (consecutiveErrors < 3) {
            backoffMs = 2000;
        } else if (consecutiveErrors < 10) {
            backoffMs = 5000;
        } else {
            backoffMs = 30000;
        }
        getLogger().warning("Bale polling error (#" + consecutiveErrors + "): " + error
                + " - retrying in " + (backoffMs / 1000) + "s");

        try {
            Thread.sleep(backoffMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void handleIncomingMessage(BaleMessage msg) {
        if (configManager.getIgnoredPlayers().contains(msg.getUsername())) return;
        if (containsBannedWord(msg.getText())) return;

        String display = msg.getDisplayName();
        String formatted = configManager.getBaleChatFormat()
                .replace("%player%", display)
                .replace("%message%", msg.getText())
                .replace("%username%", msg.getUsername() != null ? msg.getUsername() : "");

        Bukkit.getScheduler().runTask(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.hasPermission("zen.chat")) {
                    player.sendMessage(formatted);
                }
            }
            getLogger().info("[Bale] " + display + ": " + msg.getText());
        });
    }

    private boolean containsBannedWord(String message) {
        if (message == null) return false;
        String lower = message.toLowerCase();
        for (String word : configManager.getBannedWords()) {
            if (lower.contains(word.toLowerCase())) return true;
        }
        return false;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public MessageQueue getMessageQueue() {
        return messageQueue;
    }

    public BaleClient getBaleClient() {
        return baleClient;
    }
}