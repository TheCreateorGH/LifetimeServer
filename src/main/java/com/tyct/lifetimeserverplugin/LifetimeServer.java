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

import org.bukkit.entity.Player;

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
    private NicknameManager nicknameManager;
    private NameColorManager nameColorManager;
    private GroupManager groupManager;
    private NameColorMenu nameColorMenu;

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

        nicknameManager = new NicknameManager(this);
        nameColorManager = new NameColorManager(this);
        groupManager = new GroupManager(this, nicknameManager, nameColorManager);
        nicknameManager.setTabRefresher(groupManager::updateTab);
        nameColorManager.setTabRefresher(groupManager::updateTab);
        nameColorMenu = new NameColorMenu(nameColorManager);

        SaferoomCommand saferoomCommand = new SaferoomCommand(saferoomManager);

        CommandRegistry.forPlugin(this)
                .command("freeze", new FreezeCommand(freezeManager))
                .command("lockserver", new LockServerCommand(lockManager))
                .command("serverhelp", new HelpCommand(this))
                .command("lts", new LifetimeServerCommand(this))
                .command("lts-lang", new LanguageCommand())
                .command("restrictions", new RestrictionsCommand(restrictionsManager))
                .command("nosnow", new NoSnowCommand(noSnowManager))
                .command("restart-server", new RestartInCommand())
                .command("silent-join", new SilentJoinCommand())
                .command("customchat", new CustomChatCommand(customChatManager))
                .command("saferoom", saferoomCommand)
                .command("saferoomlist", saferoomCommand)
                .command("saferoomlistview", saferoomCommand)
                .command("yeet", new YeetCommand())
                .command("scale", new ScaleCommand(scaleManager))
                .command("audiosystem", new AudioSystemCommand(audioSystemModule))
                .command("citems", customItemsCommand)
                .command("waystone", new WaystoneCommand(customItemsManager))
                .command("findblock", new FindBlockCommand(findBlockManager))
                .command("dnd", new DndCommand(dndManager))
                .command("dnd-test", new DndTestCommand(dndManager))
                .command("orewatch", new OreWatchCommand(this, oreWatchManager))
                .command("pvp", new PvpCommand(pvpManager))
                .command("pinfo", new PlayerInfoCommand(this, playerInfoManager))
                .command("customize", new CustomizeCommand(nicknameManager, nameColorManager))
                .command("setname", new SetNameCommand(nicknameManager))
                .command("namecolor", new NameColorCommand(nameColorManager, nameColorMenu))
                .command("group", new GroupCommand(groupManager))
                .command("group-admin", new GroupAdminCommand(groupManager))
                .apply();
        getServer().getScheduler().runTask(this, this::refreshCustomizeAppearances);
        getServer().getPluginManager().registerEvents(new EventHandlerLTS(
                this, freezeManager, lockManager, jlLogger, scaleManager, anvilRepairManager,
                customChatManager, dndManager, composterNuuhManager, actionbarHandler,
                new AudioSystemListener(audioSystemModule), restrictionsManager, noSnowManager,
                customItemsManager, customItemsCommand, findBlockManager,
                oreWatchManager, pvpManager,
                nicknameManager, nameColorManager, groupManager, nameColorMenu), this);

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
        if (nicknameManager != null) {
            nicknameManager.reloadConfiguration();
            nameColorManager.reloadConfiguration();
            groupManager.reloadConfiguration();
            refreshCustomizeAppearances();
        }
    }

    private void refreshCustomizeAppearances() {
        if (nicknameManager == null || nameColorManager == null || groupManager == null) {
            return;
        }
        for (Player player : getServer().getOnlinePlayers()) {
            nicknameManager.apply(player);
            nameColorManager.applyTeam(player);
            groupManager.updateTab(player);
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