package com.tyct.lifetimeserverplugin.audio;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class AudioSystemCommand implements TabExecutor {
    private static final String PERMISSION = "lts.audiosystem";
    private static final List<String> ROOT = List.of("create", "remove", "list", "info", "edit");
    private static final List<String> EDIT = List.of("add_speaker", "remove_speaker", "range",
            "volume", "mute_jukebox", "preview");
    private final AudioSystemModule module;
    private final MessageSender messages = new MessageSender();

    public AudioSystemCommand(AudioSystemModule module) {
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            send(sender, "audio-system.no-permission", "&cYou do not have permission to use this command.");
            return true;
        }
        if (!module.isEnabled()) {
            send(sender, "audio-system.disabled",
                    "&eThe audio system is currently disabled because Simple Voice Chat is unavailable.");
            return true;
        }
        if (args.length == 0) {
            usage(sender);
            return true;
        }
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> create(sender, args);
            case "remove" -> remove(sender, args);
            case "list" -> list(sender);
            case "info" -> info(sender, args);
            case "edit" -> edit(sender, args);
            default -> {
                usage(sender);
                yield true;
            }
        };
    }

    private boolean create(CommandSender sender, String[] args) {
        if (args.length < 5 || args.length > 6) {
            send(sender, "audio-system.usage-create",
                    "&cUsage: /audiosystem create <id> <x> <y> <z> [world]");
            return true;
        }
        World world = args.length == 6 ? org.bukkit.Bukkit.getWorld(args[5]) : sender instanceof Player player
                ? player.getWorld() : null;
        Location base = sender instanceof Player player ? player.getLocation() : null;
        Location location = coordinates(sender, world, args[2], args[3], args[4], base);
        if (location == null || location.getBlock().getType() != org.bukkit.Material.JUKEBOX) {
            send(sender, "audio-system.invalid-master",
                    "&cA jukebox must exist at the master coordinates.");
            return true;
        }
        if (module.create(args[1], location) == null) {
            send(sender, "audio-system.exists", "&cAn audio system with that ID already exists.");
            return true;
        }
        send(sender, "audio-system.created", "&aAudio system &e{id}&a created.",
                Map.of("id", args[1]));
        return true;
    }

    private boolean remove(CommandSender sender, String[] args) {
        if (args.length != 2) {
            send(sender, "audio-system.usage-remove", "&cUsage: /audiosystem remove <id>");
            return true;
        }
        if (!module.remove(args[1])) {
            send(sender, "audio-system.not-found", "&cNo audio system with that ID exists.");
            return true;
        }
        send(sender, "audio-system.removed", "&aAudio system &e{id}&a removed.",
                Map.of("id", args[1]));
        return true;
    }

    private boolean list(CommandSender sender) {
        if (module.systems().isEmpty()) {
            send(sender, "audio-system.empty", "&7No audio systems are registered.");
            return true;
        }
        module.systems().forEach(model -> {
            Location master = model.master();
            send(sender, "audio-system.list-entry",
                    "&e{id}&7: &f{world} {x} {y} {z}&7, speakers=&f{speakers}&7, active=&f{active}",
                    Map.of("id", model.id(), "world", master.getWorld().getName(),
                            "x", Integer.toString(master.getBlockX()), "y", Integer.toString(master.getBlockY()),
                            "z", Integer.toString(master.getBlockZ()),
                            "speakers", Integer.toString(model.speakers().size()),
                            "active", Boolean.toString(model.active())));
        });
        return true;
    }

    private boolean info(CommandSender sender, String[] args) {
        if (args.length != 2) {
            send(sender, "audio-system.usage-info", "&cUsage: /audiosystem info <id>");
            return true;
        }
        AudioSystemModel model = module.find(args[1]);
        if (model == null) {
            send(sender, "audio-system.not-found", "&cNo audio system with that ID exists.");
            return true;
        }
        Location master = model.master();
        send(sender, "audio-system.info",
                "&e{id}&7 master=&f{world} {x} {y} {z}&7 range=&f{range}&7 volume=&f{volume}&7 mute_jukebox=&f{mute}",
                Map.of("id", model.id(), "world", master.getWorld().getName(),
                        "x", Integer.toString(master.getBlockX()), "y", Integer.toString(master.getBlockY()),
                        "z", Integer.toString(master.getBlockZ()), "range", Double.toString(model.range()),
                        "volume", Double.toString(model.volume()), "mute", Boolean.toString(model.muteJukebox())));
        for (Location speaker : model.speakers()) {
            send(sender, "audio-system.speaker-entry", "&7- &f{world} {x} {y} {z}",
                    Map.of("world", speaker.getWorld().getName(), "x", Integer.toString(speaker.getBlockX()),
                            "y", Integer.toString(speaker.getBlockY()), "z", Integer.toString(speaker.getBlockZ())));
        }
        return true;
    }

    private boolean edit(CommandSender sender, String[] args) {
        if (args.length < 3) {
            send(sender, "audio-system.usage-edit",
                    "&cUsage: /audiosystem edit <id> <add_speaker|remove_speaker|range|volume|mute_jukebox|preview> ...");
            return true;
        }
        AudioSystemModel model = module.find(args[1]);
        if (model == null) {
            send(sender, "audio-system.not-found", "&cNo audio system with that ID exists.");
            return true;
        }
        return switch (args[2].toLowerCase(Locale.ROOT)) {
            case "add_speaker" -> speaker(sender, args, model, true);
            case "remove_speaker" -> speaker(sender, args, model, false);
            case "range" -> numeric(sender, args, model, true);
            case "volume" -> numeric(sender, args, model, false);
            case "mute_jukebox" -> mute(sender, args, model);
            case "preview" -> {
                module.preview(model, sender instanceof Player player ? player : null);
                send(sender, "audio-system.preview", "&aAudio system preview started.");
                yield true;
            }
            default -> {
                usage(sender);
                yield true;
            }
        };
    }

    private boolean speaker(CommandSender sender, String[] args, AudioSystemModel model, boolean add) {
        if (args.length != 6 || !(sender instanceof Player player)) {
            send(sender, "audio-system.player-coordinates",
                    "&cThis speaker edit requires a player and <x> <y> <z> coordinates.");
            return true;
        }
        Location location = coordinates(sender, player.getWorld(), args[3], args[4], args[5], player.getLocation());
        if (location == null || location.getBlock().getType() != org.bukkit.Material.NOTE_BLOCK) {
            send(sender, "audio-system.invalid-speaker", "&cA note block must exist at those coordinates.");
            return true;
        }
        if (add) {
            if (!module.addSpeaker(model, location)) {
                send(sender, "audio-system.speaker-bound",
                        "&cThat note block is already bound to another audio system.");
            } else {
                send(sender, "audio-system.speaker-added", "&aSpeaker linked.");
            }
        } else if (!module.removeSpeaker(model, location)) {
            send(sender, "audio-system.speaker-missing", "&cThat speaker is not linked to this system.");
        } else {
            send(sender, "audio-system.speaker-removed", "&aSpeaker unlinked.");
        }
        return true;
    }

    private boolean numeric(CommandSender sender, String[] args, AudioSystemModel model, boolean range) {
        if (args.length != 4) {
            send(sender, "audio-system.invalid-number", "&cEnter a valid numeric value.");
            return true;
        }
        try {
            double value = Double.parseDouble(args[3]);
            if ((range && value <= 0) || (!range && (value < 0 || value > 1))) {
                throw new NumberFormatException();
            }
            if (range) {
                model.range(value);
            } else {
                model.volume(value);
            }
            module.save();
            send(sender, "audio-system.updated", "&aAudio system setting updated.");
        } catch (NumberFormatException exception) {
            send(sender, "audio-system.invalid-number", "&cEnter a valid numeric value.");
        }
        return true;
    }

    private boolean mute(CommandSender sender, String[] args, AudioSystemModel model) {
        if (args.length != 4 || (!args[3].equalsIgnoreCase("true") && !args[3].equalsIgnoreCase("false"))) {
            send(sender, "audio-system.invalid-boolean", "&cUse true or false.");
            return true;
        }
        model.muteJukebox(Boolean.parseBoolean(args[3]));
        module.save();
        send(sender, "audio-system.updated", "&aAudio system setting updated.");
        return true;
    }

    private Location coordinates(CommandSender sender, World world, String x, String y, String z, Location base) {
        if (world == null || base == null && sender instanceof Player) {
            return null;
        }
        try {
            int baseX = base == null ? 0 : base.getBlockX();
            int baseY = base == null ? 0 : base.getBlockY();
            int baseZ = base == null ? 0 : base.getBlockZ();
            return new Location(world, relative(x, baseX), relative(y, baseY), relative(z, baseZ));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private int relative(String value, int base) {
        return value.startsWith("~")
                ? base + (value.length() == 1 ? 0 : Integer.parseInt(value.substring(1)))
                : Integer.parseInt(value);
    }

    private void usage(CommandSender sender) {
        send(sender, "audio-system.usage",
                "&7/audiosystem create|remove|list|info|edit ...");
    }

    private void send(CommandSender sender, String path, String fallback) {
        send(sender, path, fallback, Map.of());
    }

    private void send(CommandSender sender, String path, String fallback, Map<String, String> placeholders) {
        messages.send(sender, path, fallback, placeholders);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return matching(ROOT, args[0]);
        }
        if (args[0].equalsIgnoreCase("create")) {
            return createCompletions(sender, args);
        }
        if (args[0].equalsIgnoreCase("edit")) {
            return editCompletions(sender, args);
        }
        if (args[0].equalsIgnoreCase("remove") || args[0].equalsIgnoreCase("info")) {
            return args.length == 2 ? matching(module.systems().stream().map(AudioSystemModel::id).toList(), args[1])
                    : List.of();
        }
        return List.of();
    }

    private List<String> createCompletions(CommandSender sender, String[] args) {
        if (args.length == 3 || args.length == 4 || args.length == 5) {
            return coordinateSuggestions(sender);
        }
        if (args.length == 6) {
            return org.bukkit.Bukkit.getWorlds().stream().map(World::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[5].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }

    private List<String> editCompletions(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return matching(module.systems().stream().map(AudioSystemModel::id).toList(), args[1]);
        }
        if (args.length == 3) {
            return matching(EDIT, args[2]);
        }
        if ((args[2].equalsIgnoreCase("add_speaker") || args[2].equalsIgnoreCase("remove_speaker"))
                && args.length >= 4 && args.length <= 6) {
            return coordinateSuggestions(sender);
        }
        if (args[2].equalsIgnoreCase("mute_jukebox") && args.length == 4) {
            return matching(List.of("true", "false"), args[3]);
        }
        return List.of();
    }

    private List<String> coordinateSuggestions(CommandSender sender) {
        List<String> suggestions = new ArrayList<>(List.of("~", "~ ~ ~"));
        if (sender instanceof Player player) {
            Block target = player.getTargetBlockExact(8);
            if (target != null) {
                suggestions.add(target.getX() + " " + target.getY() + " " + target.getZ());
            }
        }
        return suggestions;
    }

    private List<String> matching(List<String> values, String prefix) {
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }
}
