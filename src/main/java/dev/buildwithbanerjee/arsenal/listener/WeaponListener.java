package dev.buildwithbanerjee.arsenal.listener;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import dev.buildwithbanerjee.arsenal.weapon.WeaponManager;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * Turns clicks into abilities and handles ability projectiles.
 */
public class WeaponListener implements Listener {

    private final ArsenalPlugin plugin;

    public WeaponListener(ArsenalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        Weapon weapon = plugin.weapons().fromItem(player.getInventory().getItemInMainHand());
        if (weapon == null) {
            return;
        }
        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            plugin.weapons().use(player, weapon, WeaponManager.Click.LEFT);
        } else if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            if (action == Action.RIGHT_CLICK_BLOCK && plugin.getConfig().getBoolean("weapons.block-interact-on-right-click", true)) {
                event.setUseInteractedBlock(Event.Result.DENY);
            }
            plugin.weapons().use(player, weapon, WeaponManager.Click.RIGHT);
        }
    }

    /** Hitting a mob or player directly also counts as a left click. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        if (plugin.weapons().abilities().isApplyingDamage()) {
            return;
        }
        if (!(event.getDamager() instanceof Player player) || event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }
        if (!plugin.getConfig().getBoolean("weapons.trigger-left-on-hit", true)) {
            return;
        }
        Weapon weapon = plugin.weapons().fromItem(player.getInventory().getItemInMainHand());
        // Skip quietly if the click already fired the ability this swing.
        if (weapon != null && plugin.weapons().remaining(player, weapon, WeaponManager.Click.LEFT) <= 0) {
            plugin.weapons().use(player, weapon, WeaponManager.Click.LEFT);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (!projectile.getPersistentDataContainer().has(plugin.weapons().abilities().projectileKey())) {
            return;
        }
        plugin.weapons().abilities().onProjectileHit(projectile, event.getHitEntity());
    }
}
