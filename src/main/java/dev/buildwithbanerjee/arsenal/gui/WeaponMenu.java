package dev.buildwithbanerjee.arsenal.gui;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * /arsenal gui - a chest menu that shows every weapon. Admins click a weapon to receive it.
 */
public class WeaponMenu implements InventoryHolder {

    private final Inventory inventory;
    private final Map<Integer, String> slots = new HashMap<>();

    public WeaponMenu(ArsenalPlugin plugin) {
        int count = plugin.weapons().all().size();
        int rows = Math.max(3, Math.min(6, (count + 6) / 7 + 2));
        int size = rows * 9;
        this.inventory = Bukkit.createInventory(this, size, Text.component(plugin.messages().raw("gui.title")));

        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fm = filler.getItemMeta();
        if (fm != null) {
            fm.setDisplayName(" ");
            filler.setItemMeta(fm);
        }
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) {
                inventory.setItem(i, filler);
            }
        }
        int slot = 10;
        for (Weapon weapon : plugin.weapons().all()) {
            while (slot < size - 9 && (slot % 9 == 0 || slot % 9 == 8)) {
                slot++;
            }
            if (slot >= size - 9) {
                break;
            }
            ItemStack item = plugin.weapons().createItem(weapon, 1);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                List<String> lore = meta.getLore();
                if (lore != null) {
                    lore.add("");
                    lore.add(Text.color(plugin.messages().raw("gui.click-to-get")));
                    meta.setLore(lore);
                }
                item.setItemMeta(meta);
            }
            inventory.setItem(slot, item);
            slots.put(slot, weapon.id());
            slot++;
        }
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public String weaponAt(int slot) {
        return slots.get(slot);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
