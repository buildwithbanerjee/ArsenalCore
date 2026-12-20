package dev.buildwithbanerjee.arsenal.listener;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.gui.WeaponMenu;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import org.bukkit.Keyed;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;

/**
 * Soulbound weapons (kept on death, cannot be dropped), the admin weapon menu and crafting permissions.
 */
public class ProtectionListener implements Listener {

    private final ArsenalPlugin plugin;

    public ProtectionListener(ArsenalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getConfig().getBoolean("weapons.keep-on-death", true) || event.getKeepInventory()) {
            return;
        }
        Iterator<ItemStack> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack item = it.next();
            if (plugin.weapons().fromItem(item) != null) {
                it.remove();
                event.getItemsToKeep().add(item);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (plugin.getConfig().getBoolean("weapons.prevent-drop", false)
                && plugin.weapons().fromItem(event.getItemDrop().getItemStack()) != null) {
            event.setCancelled(true);
            plugin.messages().actionBar(event.getPlayer(), "weapon.cannot-drop");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getRecipe() instanceof Keyed keyed) || !plugin.weapons().isWeaponRecipe(keyed.getKey())) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Weapon weapon = plugin.weapons().fromItem(event.getRecipe().getResult());
        if (weapon != null && !player.hasPermission("arsenal.craft." + weapon.id()) && !player.hasPermission("arsenal.craft.*")) {
            event.setCancelled(true);
            plugin.messages().send(player, "weapon.cannot-craft");
        } else if (weapon != null) {
            plugin.messages().send(player, "weapon.crafted", "weapon", Text.color(weapon.displayName()));
        }
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof WeaponMenu menu)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        String id = menu.weaponAt(event.getRawSlot());
        Weapon weapon = plugin.weapons().get(id);
        if (weapon == null) {
            return;
        }
        if (!plugin.access().canUse(player, "give")) {
            plugin.messages().send(player, "access.denied");
            player.closeInventory();
            return;
        }
        for (ItemStack left : player.getInventory().addItem(plugin.weapons().createItem(weapon, 1)).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
        plugin.access().log(player, "gui give " + weapon.id());
        plugin.messages().send(player, "weapon.received", "weapon", Text.color(weapon.displayName()));
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof WeaponMenu) {
            event.setCancelled(true);
        }
    }
}
