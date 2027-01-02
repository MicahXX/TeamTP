package org.micahcode.teamTP;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.logging.Level;

public final class TeamCommand implements TabExecutor {
    private static final List<String> SUBCOMMANDS = List.of("help", "distribute", "set", "remove", "clear", "setspawn", "tp", "tphere", "list", "status", "cancel", "reload");
    private final TeamTP plugin;

    public TeamCommand(TeamTP plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages messages = plugin.messages();
        if (!sender.hasPermission("team.admin")) { messages.send(sender, "no-permission"); return true; }
        String action = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        try {
            if (action.equals("help")) { help(sender, messages); return true; }
            if (action.equals("status") && args.length == 1) {
                if (plugin.jobs().busy()) plugin.jobs().status(sender);
                else messages.send(sender, "idle");
                return true;
            }
            if (action.equals("cancel") && args.length == 1) {
                boolean busy = plugin.jobs().busy();
                plugin.jobs().cancel();
                messages.send(sender, busy ? "cancelled" : "idle");
                return true;
            }
            if (plugin.jobs().busy()) { messages.send(sender, "busy"); return true; }
            if (action.equals("reload") && args.length == 1) { plugin.loadSettings(sender); return true; }
            if (plugin.settings() == null) throw new IllegalArgumentException("TeamTP is not initialized. Check the console, then /team reload.");
            switch (action) {
                case "distribute" -> {
                    require(args.length == 1);
                    plugin.distribution().distribute(sender, plugin.settings(), messages);
                }
                case "set", "remove" -> move(sender, action, args);
                case "clear" -> {
                    require(args.length == 1 || args.length == 2 && args[1].equalsIgnoreCase("confirm"));
                    if (args.length == 1) messages.send(sender, "clear-confirm");
                    else plugin.distribution().clear(sender, plugin.settings(), messages);
                }
                case "setspawn" -> setSpawn(sender, args);
                case "tp" -> {
                    require(args.length == 2 || args.length == 6 || args.length == 8);
                    if (args.length == 2) plugin.teleports().teleport(sender, args[1], plugin.settings(), messages, plugin.spawns());
                    else plugin.teleports().teleportTo(sender, args[1], plugin.settings(), messages, destination(sender, args));
                }
                case "tphere" -> {
                    require(args.length == 2 || args.length == 6 || args.length == 8);
                    plugin.teleports().teleportTo(sender, args[1], plugin.settings(), messages, destination(sender, args));
                }
                case "list" -> {
                    require(args.length <= 2);
                    if (args.length == 1) list(sender);
                    else members(sender, plugin.settings().team(args[1]));
                }
                default -> help(sender, messages);
            }
        } catch (IllegalArgumentException error) {
            messages.send(sender, "error", "reason", error.getMessage());
        } catch (InvalidConfigurationException error) {
            plugin.getLogger().log(Level.WARNING, "Command failed: " + action, error);
            messages.send(sender, "error", "reason", "config.yml or spawns.yml has a mistake, see the console. Nothing changed.");
        } catch (Exception error) {
            plugin.getLogger().log(Level.WARNING, "Command failed: " + action, error);
            messages.send(sender, "error", "reason", "Could not complete the command; check the console. Existing configuration was retained.");
        }
        return true;
    }

    private void help(CommandSender sender, Messages messages) {
        messages.send(sender, "help");
        messages.send(sender, "help-more");
        messages.send(sender, "help-teams");
    }

    private void move(CommandSender sender, String action, String[] args) {
        boolean remove = action.equals("remove");
        require(args.length == (remove ? 2 : 3));
        Player player = Bukkit.getPlayerExact(args[1]);
        if (player == null) throw new IllegalArgumentException("Player is not online: " + args[1]);
        Settings settings = plugin.settings();
        Messages messages = plugin.messages();
        Team team = remove ? null : settings.team(args[2]);
        (remove ? plugin.teams().remove(player, settings) : plugin.teams().assign(player, team, settings)).whenComplete((saved, error) -> {
            if (error != null) {
                plugin.getLogger().log(Level.WARNING, "Could not save the team of " + player.getName(), error);
                messages.send(sender, "set-failed", "player", player.getName());
                return;
            }
            if (remove) {
                messages.send(sender, "removed", "player", player.getName());
                return;
            }
            messages.send(sender, "set", "player", player.getName(), "team", team.displayName());
            if (settings.notifyPlayers()) messages.send(player, "assigned", "team", team.displayName());
        });
    }

    private void setSpawn(CommandSender sender, String[] args) throws Exception {
        require(args.length == 2 || args.length == 6 || args.length == 8);
        Team team = plugin.settings().team(args[1]);
        Location location = destination(sender, args);
        plugin.spawns().save(team, location);
        plugin.messages().send(sender, "spawn-set", "team", team.displayName(), "location", format(location));
        if (plugin.settings().safeLocations() && SafeDestinations.noSpotNear(location, plugin.settings())) {
            plugin.messages().send(sender, "spawn-unsafe");
        }
    }

    private Location destination(CommandSender sender, String[] args) {
        Location location;
        if (args.length == 2) {
            if (!(sender instanceof Player player)) throw new IllegalArgumentException("From the console, add a world and coordinates. See /team help.");
            location = player.getLocation();
        } else {
            World world = Bukkit.getWorld(args[2]);
            if (world == null) throw new IllegalArgumentException("World is not loaded: " + args[2]);
            location = new Location(world, number(args[3]), number(args[4]), number(args[5]),
                    args.length == 8 ? (float) number(args[6]) : 0, args.length == 8 ? (float) number(args[7]) : 0);
        }
        SpawnStore.validate(location);
        return location;
    }

    private double number(String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Not a number: " + text);
        }
    }

    private void list(CommandSender sender) {
        Map<Team, Integer> counts = new HashMap<>();
        int unassigned = 0;
        int invalid = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                Optional<Team> membership = plugin.teams().membership(player, plugin.settings());
                if (membership.isPresent()) counts.merge(membership.get(), 1, Integer::sum);
                else unassigned++;
            } catch (IllegalArgumentException error) { invalid++; }
        }
        for (Team team : plugin.settings().teams()) {
            String spawn;
            try { spawn = format(plugin.spawns().get(team)); }
            catch (IllegalArgumentException error) { spawn = error.getMessage(); }
            plugin.messages().send(sender, "team-info", "id", team.id(), "team", team.displayName(), "group", team.group(),
                    "count", counts.getOrDefault(team, 0), "spawn", spawn);
        }
        plugin.messages().send(sender, "unassigned", "count", unassigned, "invalid", invalid);
    }

    private void members(CommandSender sender, Team team) {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                if (plugin.teams().membership(player, plugin.settings()).filter(team::equals).isPresent()) names.add(player.getName());
            } catch (IllegalArgumentException ignored) {
                // /team list counts broken memberships.
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        plugin.messages().send(sender, "team-members", "team", team.displayName(), "count", names.size(),
                "players", names.isEmpty() ? "-" : String.join(", ", names));
    }

    private String format(Location location) {
        return String.format(Locale.ROOT, "%s %.2f %.2f %.2f (yaw %.1f, pitch %.1f)", location.getWorld().getName(),
                location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    private void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid arguments. Use /team help.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("team.admin") || args.length == 0) return List.of();
        List<String> options = new ArrayList<>();
        if (args.length == 1) options.addAll(SUBCOMMANDS);
        else if (args.length == 2 && plugin.settings() != null && (args[0].equalsIgnoreCase("tp") || args[0].equalsIgnoreCase("tphere") || args[0].equalsIgnoreCase("setspawn") || args[0].equalsIgnoreCase("list"))) {
            plugin.settings().teams().forEach(team -> options.add(team.id()));
            if (args[0].equalsIgnoreCase("tp") || args[0].equalsIgnoreCase("tphere")) options.add("all");
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("remove"))) {
            Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("clear")) {
            options.add("confirm");
        } else if (args.length == 3 && args[0].equalsIgnoreCase("set") && plugin.settings() != null) {
            plugin.settings().teams().forEach(team -> options.add(team.id()));
        } else if (args.length == 3 && List.of("setspawn", "tp", "tphere").contains(args[0].toLowerCase(Locale.ROOT))) Bukkit.getWorlds().forEach(world -> options.add(world.getName()));
        String partial = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(partial)).toList();
    }
}
