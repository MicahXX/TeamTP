package org.micahcode.teamTP;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.matcher.NodeMatcher;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class LuckPermsTeams {
    private final LuckPerms api;

    public LuckPermsTeams(LuckPerms api) { this.api = api; }

    public CompletableFuture<Void> prepare(Settings settings) {
        CompletableFuture<Void> future = CompletableFuture.completedFuture(null);
        for (Team team : settings.teams()) {
            future = future.thenCompose(ignored -> api.getGroupManager().createAndLoadGroup(team.group()).thenApply(group -> null));
        }
        return future;
    }

    public Optional<Team> membership(Player player, Settings settings) {
        User user = api.getUserManager().getUser(player.getUniqueId());
        if (user == null) throw new IllegalArgumentException("LuckPerms data is not loaded for " + player.getName() + ".");
        List<Team> matches = new ArrayList<>();
        for (Node node : user.getNodes()) {
            if (!(node instanceof InheritanceNode parent) || !isTeamNode(node, settings)) continue;
            if (!node.getValue() || node.hasExpiry() || !node.getContexts().isEmpty()) {
                throw new IllegalArgumentException("Unsupported temporary/contextual/negated team parent on " + player.getName() + ". Redistribute first.");
            }
            settings.teams().stream().filter(team -> team.group().equals(parent.getGroupName())).forEach(matches::add);
        }
        if (matches.size() > 1) throw new IllegalArgumentException("Multiple team groups on " + player.getName() + ". Redistribute first.");
        return matches.stream().findFirst();
    }

    public CompletableFuture<Boolean> assign(Player player, Team team, Settings settings) {
        return replace(player, InheritanceNode.builder(team.group()).build(), settings);
    }

    public CompletableFuture<Boolean> remove(Player player, Settings settings) {
        return replace(player, null, settings);
    }

    /** Everyone in a team, including players who are offline. */
    public CompletableFuture<Set<UUID>> members(Settings settings) {
        CompletableFuture<Set<UUID>> future = CompletableFuture.completedFuture(new HashSet<>());
        for (Team team : settings.teams()) {
            NodeMatcher<Node> inTeam = NodeMatcher.key("group." + team.group());
            future = future.thenCombine(api.getUserManager().searchAll(inTeam), (all, found) -> {
                all.addAll(found.keySet());
                return all;
            });
        }
        return future;
    }

    public CompletableFuture<Boolean> clear(UUID player, Settings settings) {
        return api.getUserManager().modifyUser(player, user -> user.data().clear(node -> isTeamNode(node, settings)))
                .thenApply(ignored -> true);
    }

    private CompletableFuture<Boolean> replace(Player player, InheritanceNode replacement, Settings settings) {
        User user = api.getUserManager().getUser(player.getUniqueId());
        if (user == null) return CompletableFuture.failedFuture(new IllegalStateException("LuckPerms user not loaded."));
        List<Node> previous = user.getNodes().stream().filter(node -> isTeamNode(node, settings)).toList();
        try {
            user.data().clear(node -> isTeamNode(node, settings));
            if (replacement != null) user.data().add(replacement);
            return api.getUserManager().saveUser(user).handle((ignored, error) -> {
                if (error != null) {
                    if (replacement != null) user.data().remove(replacement);
                    previous.forEach(user.data()::add);
                    throw new java.util.concurrent.CompletionException(error);
                }
                return true;
            });
        } catch (RuntimeException error) {
            if (replacement != null) user.data().remove(replacement);
            previous.forEach(user.data()::add);
            return CompletableFuture.failedFuture(error);
        }
    }

    private boolean isTeamNode(Node node, Settings settings) {
        return node instanceof InheritanceNode parent
                && settings.teams().stream().anyMatch(team -> team.group().equals(parent.getGroupName()));
    }
}
