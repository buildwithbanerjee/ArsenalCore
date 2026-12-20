package dev.buildwithbanerjee.arsenal.listener;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import org.bukkit.entity.Player;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Join, quit and kill tracking for the scoreboard, events and first-join rewards.
 */
public class PlayerListener implements Listener {

    private final ArsenalPlugin plugin;

    public PlayerListener(ArsenalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.board().show(player);
        if (!player.hasPlayedBefore()) {
            plugin.rewards().giveFirstJoin(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.board().remove(event.getPlayer());
        plugin.events().removeFromBossBar(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        plugin.events().recordKill(killer, event.getEntity());
        String mode = plugin.getConfig().getString("weapons.kill-counter", "PLAYERS").toUpperCase(java.util.Locale.ROOT);
        boolean count = mode.equals("ALL") || (mode.equals("PLAYERS") && event.getEntity() instanceof Player);
        Weapon weapon = plugin.weapons().fromItem(killer.getInventory().getItemInMainHand());
        if (weapon != null) {
            if (count) {
                plugin.weapons().addKill(killer.getInventory().getItemInMainHand());
            }
            if (!(event.getEntity() instanceof Player) || plugin.getConfig().getBoolean("mastery.xp-from-player-kills", true)) {
                plugin.mastery().award(killer, weapon,
                        plugin.getConfig().getLong("mastery.xp-per-kill", 25L), "kill");
            }
        }
    }
}
