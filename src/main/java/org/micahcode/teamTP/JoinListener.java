package org.micahcode.teamTP;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public final class JoinListener implements Listener {
    private final TeamTP plugin;

    public JoinListener(TeamTP plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Settings settings = plugin.settings();
        Player player = event.getPlayer();
        if (settings == null || !settings.assignOnJoin() || !Participant.eligible(player, settings)) return;
        try {
            if (plugin.teams().membership(player, settings).isPresent()) return;
            Team team = smallest(settings);
            Messages messages = plugin.messages();
            plugin.teams().assign(player, team, settings).whenComplete((saved, error) -> {
                if (error != null) plugin.getLogger().log(Level.WARNING, "Could not save the team of " + player.getName(), error);
                else if (settings.notifyPlayers()) messages.send(player, "assigned", "team", team.displayName());
            });
        } catch (IllegalArgumentException error) {
            plugin.getLogger().warning("No team given to " + player.getName() + ": " + error.getMessage());
        }
    }

    private Team smallest(Settings settings) {
        Map<Team, Integer> counts = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                plugin.teams().membership(player, settings).ifPresent(team -> counts.merge(team, 1, Integer::sum));
            } catch (IllegalArgumentException ignored) {
                // /team list reports broken memberships; they do not count towards a team.
            }
        }
        int lowest = settings.teams().stream().mapToInt(team -> counts.getOrDefault(team, 0)).min().orElse(0);
        List<Team> smallest = settings.teams().stream().filter(team -> counts.getOrDefault(team, 0) == lowest).toList();
        return smallest.get(ThreadLocalRandom.current().nextInt(smallest.size()));
    }
}
