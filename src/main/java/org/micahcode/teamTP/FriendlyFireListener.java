package org.micahcode.teamTP;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.Optional;

public final class FriendlyFireListener implements Listener {
    private final TeamTP plugin;

    public FriendlyFireListener(TeamTP plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Settings settings = plugin.settings();
        if (settings == null || settings.friendlyFire() || !(event.getEntity() instanceof Player victim)) return;
        Entity damager = event.getDamager();
        Object source = damager instanceof Projectile projectile ? projectile.getShooter() : damager;
        // TNT, end crystals and potion clouds are the damager themselves.
        if (!(source instanceof Player)) source = event.getDamageSource().getCausingEntity();
        if (!(source instanceof Player attacker) || attacker.equals(victim)) return;
        try {
            Optional<Team> team = plugin.teams().membership(victim, settings);
            if (team.isPresent() && team.equals(plugin.teams().membership(attacker, settings))) event.setCancelled(true);
        } catch (IllegalArgumentException ignored) {
            // A broken or unloaded membership protects nobody.
        }
    }
}
