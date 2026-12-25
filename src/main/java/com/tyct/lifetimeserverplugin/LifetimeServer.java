package com.tyct.lifetimeserverplugin;


import com.tyct.lifetimeserverplugin.commands.*;
import com.tyct.lifetimeserverplugin.manager.*;
import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import com.tyct.lifetimeserverplugin.utils.CommandRegistry;
import com.tyct.lifetimeserverplugin.utils.PlayerJLLogger;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.audio.AudioSystemCommand;
import com.tyct.lifetimeserverplugin.audio.AudioSystemListener;
import com.tyct.lifetimeserverplugin.audio.AudioSystemModule;
import com.tyct.lifetimeserverplugin.customitems.CustomItemFactory;
import com.tyct.lifetimeserverplugin.customitems.CustomItemsConfig;
import com.tyct.lifetimeserverplugin.customitems.CustomItemsManager;
import com.tyct.lifetimeserverplugin.orewatch.OreWatchManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.logging.Level;
import java.sql.SQLException;

import com.tyct.lifetimeserverplugin.utils.LanguageMerger;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

// REMOVE THIS AND THE LINE ABOVE BEFORE THE NEXT COMMIT, ITS JUST FOR GRADLEW TO BUILD THE NEWEST VERSION

public final class LifetimeServer extends JavaPlugin {
    private ActionbarHandler actionbarHandler;
    private CustomChatManager customChatManager;
    private ComposterNuuhManager composterNuuhManager;
    private SaferoomManager saferoomManager;
    private MessageSender messageSender;
    private AudioSystemModule audioSystemModule;
    private RestrictionsManager restrictionsManager;
    private NoSnowManager noSnowManager;
    private CustomItemsManager customItemsManager;
    private CustomItemsConfig customItemsConfig;
    private FindBlockManager findBlockManager;
    private OreWatchManager oreWatchManager;
    private DndManager dndManager;
    private PvpManager pvpManager;
    private PlayerInfoManager playerInfoManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateLegacyLanguageFile();
        migrateLanguageVersion();
        migrateLanguageStructure();
        migrateMessagesToLanguage();
        reloadConfig();
        messageSender = new MessageSender(this);
        messageSender.reload();
        noSnowManager = new NoSnowManager(this);

        actionbarHandler = ActionbarHandler.get(this);
        customChatManager = new CustomChatManager(this, actionbarHandler);
        dndManager = new DndManager(this, actionbarHandler);
        pvpManager = new PvpManager(this, actionbarHandler);
        FreezeManager freezeManager = new FreezeManager();
        ServerLockManager lockManager = new ServerLockManager();
        ScaleManager scaleManager = new ScaleManager(this);
        AnvilRepairManager anvilRepairManager = new AnvilRepairManager(this);
        PlayerJLLogger jlLogger = new PlayerJLLogger();
        saferoomManager = new SaferoomManager(this);
        composterNuuhManager = new ComposterNuuhManager(this);
        audioSystemModule = new AudioSystemModule(this);
        audioSystemModule.enable();
        restrictionsManager = new RestrictionsManager(this, actionbarHandler);
        customItemsConfig = new CustomItemsConfig(this);
        CustomItemFactory customItemFactory = new CustomItemFactory(this, customItemsConfig);
        customItemsManager = new CustomItemsManager(
                this, customItemsConfig, customItemFactory, restrictionsManager);
        CustomItemsCommand customItemsCommand =
                new CustomItemsCommand(customItemFactory);
        findBlockManager = new FindBlockManager(this);
        try {
            oreWatchManager = new OreWatchManager(this);
        } catch (SQLException exception) {
            getLogger().log(Level.SEVERE, "Could not initialize Ore Watch storage.", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        playerInfoManager = new PlayerInfoManager(this);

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
        if (getCommand("lts-lang") != null) {
            LanguageCommand cmd = new LanguageCommand();
            getCommand("lts-lang").setExecutor(cmd);
            getCommand("lts-lang").setTabCompleter(cmd);
        }
        if (getCommand("restrictions") != null) {
            RestrictionsCommand cmd = new RestrictionsCommand(restrictionsManager);
            getCommand("restrictions").setExecutor(cmd);
            getCommand("restrictions").setTabCompleter(cmd);
        }
        if (getCommand("nosnow") != null) {
            NoSnowCommand cmd = new NoSnowCommand(noSnowManager);
            getCommand("nosnow").setExecutor(cmd);
            getCommand("nosnow").setTabCompleter(cmd);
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
        if (getCommand("audiosystem") != null) {
            AudioSystemCommand cmd = new AudioSystemCommand(audioSystemModule);
            getCommand("audiosystem").setExecutor(cmd);
            getCommand("audiosystem").setTabCompleter(cmd);
        }
        if (getCommand("citems") != null) {
            getCommand("citems").setExecutor(customItemsCommand);
            getCommand("citems").setTabCompleter(customItemsCommand);
        }
        if (getCommand("waystone") != null) {
            WaystoneCommand cmd = new WaystoneCommand(customItemsManager);
            getCommand("waystone").setExecutor(cmd);
            getCommand("waystone").setTabCompleter(cmd);
        }
        if (getCommand("findblock") != null) {
            FindBlockCommand cmd = new FindBlockCommand(findBlockManager);
            getCommand("findblock").setExecutor(cmd);
            getCommand("findblock").setTabCompleter(cmd);
        }
        if (getCommand("dnd") != null) {
            DndCommand cmd = new DndCommand(dndManager);
            getCommand("dnd").setExecutor(cmd);
            getCommand("dnd").setTabCompleter(cmd);
        }
        if (getCommand("dnd-test") != null) {
            DndTestCommand cmd = new DndTestCommand(dndManager);
            getCommand("dnd-test").setExecutor(cmd);
            getCommand("dnd-test").setTabCompleter(cmd);
        }
        if (getCommand("orewatch") != null) {
            OreWatchCommand cmd = new OreWatchCommand(this, oreWatchManager);
            getCommand("orewatch").setExecutor(cmd);
            getCommand("orewatch").setTabCompleter(cmd);
        }
        if (getCommand("pvp") != null) {
            PvpCommand cmd = new PvpCommand(pvpManager);
            getCommand("pvp").setExecutor(cmd);
            getCommand("pvp").setTabCompleter(cmd);
        }
        if (getCommand("pinfo") != null) {
            PlayerInfoCommand cmd = new PlayerInfoCommand(this, playerInfoManager);
            getCommand("pinfo").setExecutor(cmd);
            getCommand("pinfo").setTabCompleter(cmd);
        }
        getServer().getPluginManager().registerEvents(new EventHandlerLTS(
                this, freezeManager, lockManager, jlLogger, scaleManager, anvilRepairManager,
                customChatManager, dndManager, composterNuuhManager, actionbarHandler,
                new AudioSystemListener(audioSystemModule), restrictionsManager, noSnowManager,
                customItemsManager, customItemsCommand, findBlockManager,
                oreWatchManager, pvpManager), this);

        getLogger().info("LifetimeServer has been enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (oreWatchManager != null) {
            oreWatchManager.close();
        }
        if (findBlockManager != null) {
            findBlockManager.close();
        }
        if (dndManager != null) {
            dndManager.close();
        }
        if (audioSystemModule != null) {
            audioSystemModule.shutdown();
        }
        if (restrictionsManager != null) {
            restrictionsManager.close();
        }
        if (customChatManager != null) {
            customChatManager.close();
        }
        if (customItemsManager != null) {
            customItemsManager.close();
        }
        if (composterNuuhManager != null) {
            composterNuuhManager.close();
        }
        if (actionbarHandler != null) {
            actionbarHandler.close();
        }
        getLogger().info("LifetimeServer has been disabled.");
    }

    public MessageSender getMessageSender() {
        return messageSender;
    }

    public void reloadLanguage() {
        messageSender.reload();
    }

    public void reloadPlugin() {
        reloadConfig();
        reloadLanguage();
        if (noSnowManager != null) {
            noSnowManager.reloadConfiguration();
        }
        if (customChatManager != null) {
            customChatManager.reloadConfiguration();
        }
        if (dndManager != null) {
            dndManager.reloadConfiguration();
        }
        if (composterNuuhManager != null) {
            composterNuuhManager.reloadConfiguration();
        }
        if (saferoomManager != null) {
            saferoomManager.reload();
        }
        if (restrictionsManager != null) {
            restrictionsManager.reloadConfiguration();
        }
        if (customItemsConfig != null) {
            customItemsConfig.reload();
        }
        if (oreWatchManager != null) {
            oreWatchManager.reloadConfiguration();
        }
    }

    private void migrateMessagesToLanguage() {
        boolean migrated = false;
        ConfigurationSection messages = getConfig().getConfigurationSection("messages");
        if (messages != null) {
            File languageFile = new File(getDataFolder(), "lang/en.yml");
            FileConfiguration language = YamlConfiguration.loadConfiguration(languageFile);
            for (String key : messages.getKeys(true)) {
                if (!messages.isConfigurationSection(key)) {
                    language.set(key, messages.get(key));
                }
            }
            saveLanguage(languageFile, language);
            getConfig().set("messages", null);
            migrated = true;
        }

        ConfigurationSection customChatMessages =
                getConfig().getConfigurationSection("customchat.messages");
        if (customChatMessages != null) {
            File languageFile = new File(getDataFolder(), "lang/en.yml");
            FileConfiguration language = YamlConfiguration.loadConfiguration(languageFile);
            for (String key : customChatMessages.getKeys(true)) {
                if (!customChatMessages.isConfigurationSection(key)) {
                    language.set("customchat." + key, customChatMessages.get(key));
                }
            }

            saveLanguage(languageFile, language);
            getConfig().set("customchat.messages", null);
            migrated = true;
        }

        if (migrated) {
            saveConfig();
            getLogger().info("Migrated messages from config.yml into lang/en.yml.");
        }
    }

    private void migrateLanguageStructure() {
        File languageFile = new File(getDataFolder(), "lang/en.yml");
        FileConfiguration language = YamlConfiguration.loadConfiguration(languageFile);
        boolean migrated = false;

        ConfigurationSection messages = language.getConfigurationSection("messages");
        if (messages != null) {
            for (String key : messages.getKeys(true)) {
                if (!messages.isConfigurationSection(key) && !language.contains(key)) {
                    language.set(key, messages.get(key));
                    migrated = true;
                }
            }
            language.set("messages", null);
            migrated = true;
        }

        ConfigurationSection customChatMessages =
                language.getConfigurationSection("customchat.messages");
        if (customChatMessages != null) {
            for (String key : customChatMessages.getKeys(true)) {
                String target = "customchat." + key;
                if (!customChatMessages.isConfigurationSection(key) && !language.contains(target)) {
                    language.set(target, customChatMessages.get(key));
                    migrated = true;
                }
            }
            language.set("customchat.messages", null);
            migrated = true;
        }

        if (migrated) {
            saveLanguage(languageFile, language);
            getLogger().info("Migrated nested language message paths.");
        }
    }

    private void migrateLanguageVersion() {
        InputStream resource = getResource("lang/en.yml");
        if (resource == null) {
            getLogger().warning("Bundled lang/en.yml resource not found; skipping language version check.");
            return;
        }
        File languageFile = new File(getDataFolder(), "lang/en.yml");
        try {
            String bundledText = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
            int targetVersion = LanguageMerger.version(bundledText);
            if (targetVersion <= 0) {
                return;
            }
            if (!languageFile.isFile()) {
                File parent = languageFile.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    getLogger().warning("Could not create language directory.");
                    return;
                }
                Files.writeString(languageFile.toPath(), bundledText, StandardCharsets.UTF_8);
                getLogger().info("Created lang/en.yml from bundled defaults (version " + targetVersion + ").");
                return;
            }
            String currentText = Files.readString(languageFile.toPath(), StandardCharsets.UTF_8);
            if (LanguageMerger.version(currentText) >= targetVersion) {
                return;
            }
            LanguageMerger.MergeResult result =
                    LanguageMerger.merge(bundledText, currentText, targetVersion);
            if (result == null) {
                getLogger().warning("Language merge validation failed; leaving lang/en.yml unchanged.");
                return;
            }
            Files.writeString(languageFile.toPath(), result.text(), StandardCharsets.UTF_8);
            if (result.addedKeys() > 0) {
                getLogger().info("Added " + result.addedKeys()
                        + " language keys to lang/en.yml (version " + targetVersion + ").");
            } else {
                getLogger().info("Updated lang/en.yml to language version " + targetVersion + ".");
            }
        } catch (IOException exception) {
            getLogger().log(Level.SEVERE, "Could not migrate language file version.", exception);
        }
    }

    private void migrateLegacyLanguageFile() {
        File legacy = new File(getDataFolder(), "lang.yml");
        File target = new File(getDataFolder(), "lang/en.yml");
        if (!legacy.exists() || target.exists()) {
            return;
        }
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            getLogger().warning("Could not create language directory during migration.");
            return;
        }
        try {
            YamlConfiguration.loadConfiguration(legacy).save(target);
            if (!legacy.delete()) {
                getLogger().warning("Could not remove legacy lang.yml after migration.");
            }
        } catch (IOException exception) {
            getLogger().log(Level.SEVERE, "Could not migrate legacy lang.yml.", exception);
        }
    }

    private void saveLanguage(File file, FileConfiguration language) {
        try {
            language.save(file);
        } catch (IOException exception) {
            getLogger().log(Level.SEVERE, "Could not save migrated language file.", exception);
        }
    }
}