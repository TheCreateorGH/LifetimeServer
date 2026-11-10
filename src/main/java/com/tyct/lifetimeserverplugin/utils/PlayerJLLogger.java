package com.tyct.lifetimeserverplugin.utils;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.bukkit.plugin.java.JavaPlugin;

public class PlayerJLLogger {
    private File logFile;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JavaPlugin plugin = JavaPlugin.getProvidingPlugin(getClass());

    public PlayerJLLogger() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        
        logFile = new File(plugin.getDataFolder(), "join-leave-logs.log");
        if (!logFile.exists()) {
            try {
                logFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Could not create join-leave-logs.log file!");
                e.printStackTrace();
            }
        }
    }

    public synchronized void logJoin(String playerName) {
        writeLog("Player " + playerName + " joined");
    }

    public synchronized void logLeave(String playerName, String reason) {
        writeLog("Player " + playerName + " left due to " + reason);
    }

    private void writeLog(String message) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String line = "[" + timestamp + "] " + message + "\n";

        try (FileWriter fw = new FileWriter(logFile, true);
             PrintWriter pw = new PrintWriter(fw)) {
            pw.print(line);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to write to join-leave-logs.log: " + e.getMessage());
        }
    }    
}
