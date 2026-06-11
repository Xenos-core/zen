package com.macronis.zen.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import com.macronis.zen.ZenBaleBridge;

import java.io.File;
import java.util.List;

public class ConfigManager {

    private final ZenBaleBridge plugin;
    private FileConfiguration config;
    private File configFile;

    public ConfigManager(ZenBaleBridge plugin) {
        this.plugin = plugin;
    }

    public void loadConfig() {
        configFile = new File(plugin.getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            plugin.saveDefaultConfig();
        }
        config = YamlConfiguration.loadConfiguration(configFile);
    }

    public void reloadConfig() {
        config = YamlConfiguration.loadConfiguration(configFile);
    }

    public String getToken() {
        return config.getString("bale.token", "");
    }

    public String getGroupId() {
        return config.getString("bale.group-id", "");
    }

    public String getApiBase() {
        return config.getString("bale.api-base", "https://tapi.bale.ai");
    }

    public int getPollInterval() {
        return config.getInt("bale.poll-interval", 3);
    }

    public int getTimeout() {
        return config.getInt("bale.timeout", 30);
    }

    public boolean isMinecraftToBale() {
        return config.getBoolean("bridge.minecraft-to-bale", true);
    }

    public boolean isBaleToMinecraft() {
        return config.getBoolean("bridge.bale-to-minecraft", true);
    }

    public boolean isJoinLeaveEnabled() {
        return config.getBoolean("bridge.join-leave-events", true);
    }

    public boolean isDeathEnabled() {
        return config.getBoolean("bridge.death-events", false);
    }

    public boolean isAdvancementEnabled() {
        return config.getBoolean("bridge.advancement-events", false);
    }

    public boolean isCommandEvents() {
        return config.getBoolean("bridge.command-events", true);
    }

    public String getMinecraftChatFormat() {
        return config.getString("formatting.minecraft-chat-format", "§7[Bale] §b%player%§7: %message%");
    }

    public String getBaleChatFormat() {
        return config.getString("formatting.bale-chat-format", "§7[MC] §a%player%§7: %message%");
    }

    public String getJoinFormat() {
        return config.getString("formatting.join-format", "§a+ §7%player% joined the game");
    }

    public String getLeaveFormat() {
        return config.getString("formatting.leave-format", "§c- §7%player% left the game");
    }

    public List<String> getIgnoredPlayers() {
        return config.getStringList("filters.ignored-players");
    }

    public List<String> getBannedWords() {
        return config.getStringList("filters.banned-words");
    }

    public int getMessagesPerMinute() {
        return config.getInt("rate-limiter.messages-per-minute", 20);
    }

    public int getBurst() {
        return config.getInt("rate-limiter.burst", 5);
    }

    public boolean isValid() {
        String token = getToken();
        String groupId = getGroupId();
        return token != null && !token.isEmpty() && !token.equals("YOUR_BALE_BOT_TOKEN")
                && groupId != null && !groupId.isEmpty() && !groupId.equals("YOUR_GROUP_ID");
    }
}