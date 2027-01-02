package org.micahcode.teamTP;

import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import static org.mockito.Mockito.*;

class FriendlyFireListenerTest {
    private final TeamTP plugin = mock(TeamTP.class);
    private final LuckPermsTeams teams = mock(LuckPermsTeams.class);
    private final Player attacker = mock(Player.class);
    private final Player victim = mock(Player.class);

    private EntityDamageByEntityEvent damage(Entity damager, String attackerTeam, String victimTeam) {
        var config = SettingsTest.defaults();
        config.set("pvp.friendly-fire", false);
        Settings settings = Settings.parse(config);
        when(plugin.settings()).thenReturn(settings);
        when(plugin.teams()).thenReturn(teams);
        when(teams.membership(attacker, settings)).thenReturn(Optional.of(settings.team(attackerTeam)));
        when(teams.membership(victim, settings)).thenReturn(Optional.of(settings.team(victimTeam)));
        DamageSource source = mock(DamageSource.class);
        when(source.getCausingEntity()).thenReturn(attacker);
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getEntity()).thenReturn(victim);
        when(event.getDamager()).thenReturn(damager);
        when(event.getDamageSource()).thenReturn(source);
        new FriendlyFireListener(plugin).onDamage(event);
        return event;
    }

    @Test
    void stopsHitsAndExplosionsFromTeammates() {
        verify(damage(attacker, "a", "a")).setCancelled(true);
        verify(damage(mock(TNTPrimed.class), "a", "a")).setCancelled(true);
    }

    @Test
    void allowsExplosionsFromOtherTeams() {
        verify(damage(mock(TNTPrimed.class), "a", "b"), never()).setCancelled(true);
    }
}
