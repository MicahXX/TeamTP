package org.micahcode.teamTP;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.logging.Level;

public final class DistributionService {
    private final JavaPlugin plugin;
    private final LuckPermsTeams teams;
    private final JobRunner jobs;
    private final Executor mainThread;

    public DistributionService(JavaPlugin plugin, LuckPermsTeams teams, JobRunner jobs, Executor mainThread) {
        this.plugin = plugin;
        this.teams = teams;
        this.jobs = jobs;
        this.mainThread = mainThread;
    }

    public void distribute(CommandSender sender, Settings settings, Messages messages) {
        List<Player> players = Bukkit.getOnlinePlayers().stream().filter(player -> Participant.eligible(player, settings))
                .map(player -> (Player) player).toList();
        if (players.isEmpty()) throw new IllegalArgumentException("No eligible online players.");
        Map<Player, Team> assignments = BalancedTeams.assign(players, settings.teams(), new Random());
        List<Participant> participants = assignments.entrySet().stream().map(entry -> new Participant(entry.getKey(), entry.getValue())).toList();
        jobs.start("distribution", sender, messages, settings, participants, settings.concurrentSaves(), participant -> {
            if (!participant.current(settings)) return CompletableFuture.completedFuture(false);
            return teams.assign(participant.player(), participant.team(), settings).thenApplyAsync(success -> {
                if (success && settings.notifyPlayers() && participant.current(settings)) {
                    messages.send(participant.player(), "assigned", "team", participant.team().displayName());
                }
                return success;
            }, mainThread);
        }, success -> {
            messages.send(sender, success ? "balanced" : "partial-distribution");
        });
    }

    public void clear(CommandSender sender, Settings settings, Messages messages) {
        teams.members(settings).whenCompleteAsync((players, error) -> {
            if (error != null) {
                plugin.getLogger().log(Level.WARNING, "Could not look up who is in a team", error);
                messages.send(sender, "clear-failed");
            } else if (players.isEmpty()) {
                messages.send(sender, "clear-nobody");
            } else if (jobs.busy()) {
                messages.send(sender, "busy");
            } else {
                jobs.start("clearing teams", sender, messages, settings, players, settings.concurrentSaves(),
                        player -> teams.clear(player, settings),
                        success -> messages.send(sender, success ? "cleared" : "clear-failed"));
            }
        }, mainThread);
    }
}
