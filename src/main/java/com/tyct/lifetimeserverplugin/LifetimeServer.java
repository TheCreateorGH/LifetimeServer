package com.tyct.lifetimeserverplugin;


import com.tyct.lifetimeserverplugin.commands.FreezeCommand;
import com.tyct.lifetimeserverplugin.commands.HelpCommand;
import com.tyct.lifetimeserverplugin.commands.LifetimeServerCommand;
import com.tyct.lifetimeserverplugin.commands.LockServerCommand;
import com.tyct.lifetimeserverplugin.commands.CustomChatCommand;
import com.tyct.lifetimeserverplugin.commands.RestartInCommand;
import com.tyct.lifetimeserverplugin.commands.SilentJoinCommand;
import com.tyct.lifetimeserverplugin.commands.SaferoomCommand;
import com.tyct.lifetimeserverplugin.commands.ScaleCommand;
import com.tyct.lifetimeserverplugin.commands.YeetCommand;
import com.tyct.lifetimeserverplugin.manager.AnvilRepairManager;
import com.tyct.lifetimeserverplugin.manager.FreezeManager;
import com.tyct.lifetimeserverplugin.manager.ServerLockManager;
import com.tyct.lifetimeserverplugin.manager.ScaleManager;
import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import com.tyct.lifetimeserverplugin.utils.PlayerJLLogger;
import com.tyct.lifetimeserverplugin.manager.CustomChatManager;
import com.tyct.lifetimeserverplugin.manager.SaferoomManager;
import com.tyct.lifetimeserverplugin.manager.ComposterNuuhManager;

import java.io.File;
import java.io.IOException;
import java.util.logging.Level;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class LifetimeServer extends JavaPlugin {
    private ActionbarHandler actionbarHandler;
    private CustomChatManager customChatManager;
    private ComposterNuuhManager composterNuuhManager;
    private SaferoomManager saferoomManager;
    private FileConfiguration language;

    @SuppressWarnings("null")
    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("lang.yml", false);
        reloadLanguage();
        migrateMessagesToLanguage();
        reloadConfig();

        actionbarHandler = ActionbarHandler.get(this);
        customChatManager = new CustomChatManager(this, actionbarHandler);
        FreezeManager freezeManager = new FreezeManager();
        ServerLockManager lockManager = new ServerLockManager();
        ScaleManager scaleManager = new ScaleManager(this);
        AnvilRepairManager anvilRepairManager = new AnvilRepairManager(this);
        PlayerJLLogger jlLogger = new PlayerJLLogger();
        saferoomManager = new SaferoomManager(this);
        composterNuuhManager = new ComposterNuuhManager(this);

        if (getCommand("freeze") != null) {
            FreezeCommand cmd = new FreezeCommand(freezeManager);
            getCommand("freeze").setExecutor(cmd);
            getCommand("freeze").setTabCompleter(cmd);
        }
        if (getCommand("lockserver") != null) {
            getCommand("lockserver").setExecutor(new LockServerCommand(lockManager));
        }
        if (getCommand("serverhelp") != null) {
            getCommand("serverhelp").setExecutor(new HelpCommand());
        }
        if (getCommand("lts") != null) {
            LifetimeServerCommand cmd = new LifetimeServerCommand(this);
            getCommand("lts").setExecutor(cmd);
            getCommand("lts").setTabCompleter(cmd);
        }
        if (getCommand("restart-server") != null) {
            getCommand("restart-server").setExecutor(new RestartInCommand());
        }
        if (getCommand("silent-join") != null) {
            SilentJoinCommand cmd = new SilentJoinCommand();
            getCommand("silent-join").setExecutor(cmd);
            getCommand("silent-join").setTabCompleter(cmd);
        }
        if (getCommand("customchat") != null) {
            CustomChatCommand cmd = new CustomChatCommand(customChatManager);
            getCommand("customchat").setExecutor(cmd);
            getCommand("customchat").setTabCompleter(cmd);
        }
        if (getCommand("saferoom") != null
                && getCommand("saferoomlist") != null
                && getCommand("saferoomlistview") != null) {
            SaferoomCommand cmd = new SaferoomCommand(saferoomManager);
            getCommand("saferoom").setExecutor(cmd);
            getCommand("saferoom").setTabCompleter(cmd);
            getCommand("saferoomlist").setExecutor(cmd);
            getCommand("saferoomlist").setTabCompleter(cmd);
            getCommand("saferoomlistview").setExecutor(cmd);
        }
        if (getCommand("yeet") != null) {
            YeetCommand cmd = new YeetCommand();
            getCommand("yeet").setExecutor(cmd);
            getCommand("yeet").setTabCompleter(cmd);
        }
        if (getCommand("scale") != null) {
            getCommand("scale").setExecutor(new ScaleCommand(scaleManager));
        }
        getServer().getPluginManager().registerEvents(new EventHandlerLTS(
                this, freezeManager, lockManager, jlLogger, scaleManager, anvilRepairManager,
                customChatManager, composterNuuhManager, actionbarHandler), this);

        getLogger().info("LifetimeServer has been enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (customChatManager != null) {
            customChatManager.close();
        }
        if (composterNuuhManager != null) {
            composterNuuhManager.close();
        }
        if (actionbarHandler != null) {
            actionbarHandler.close();
        }
        getLogger().info("LifetimeServer has been disabled.");
    }

    public FileConfiguration getLanguage() {
        return language;
    }

    public void reloadLanguage() {
        File languageFile = new File(getDataFolder(), "lang.yml");
        language = YamlConfiguration.loadConfiguration(languageFile);
    }

    public void reloadPlugin() {
        reloadConfig();
        reloadLanguage();
        if (customChatManager != null) {
            customChatManager.reloadConfiguration();
        }
        if (composterNuuhManager != null) {
            composterNuuhManager.reloadConfiguration();
        }
        if (saferoomManager != null) {
            saferoomManager.reload();
        }
    }

    private void migrateMessagesToLanguage() {
        boolean migrated = false;
        ConfigurationSection messages = getConfig().getConfigurationSection("messages");
        if (messages != null) {
            for (String key : messages.getKeys(true)) {
                if (!messages.isConfigurationSection(key)) {
                    language.set("messages." + key, messages.get(key));
                }
            }
            getConfig().set("messages", null);
            migrated = true;
        }

        ConfigurationSection customChatMessages =
                getConfig().getConfigurationSection("customchat.messages");
        if (customChatMessages != null) {
            for (String key : customChatMessages.getKeys(true)) {
                if (!customChatMessages.isConfigurationSection(key)) {
                    language.set("customchat.messages." + key, customChatMessages.get(key));
                }
            }
            getConfig().set("customchat.messages", null);
            migrated = true;
        }

        if (migrated) {
            saveConfig();
            saveResource("lang.yml", false);
            try {
                language.save(new File(getDataFolder(), "lang.yml"));
            } catch (IOException exception) {
                getLogger().log(Level.SEVERE, "Could not save migrated lang.yml.", exception);
            }
            getLogger().info("Migrated messages from config.yml into lang.yml.");
        }
    }
}