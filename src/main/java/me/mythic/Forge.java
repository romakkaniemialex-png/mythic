package me.mythic;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

/** The altar crafting screen: your grid on the left, the recipe on the right, anvil to forge. */
public class Forge implements Listener {
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int[] GUIDE = {14, 15, 16, 23, 24, 25, 32, 33, 34};
    private static final int BUTTON = 49;

    private static class Menu implements InventoryHolder {
        final Weapon weapon;
        ItemStack[] recipe;
        Inventory inv;
        Menu(Weapon weapon) { this.weapon = weapon; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final MythicPlugin plugin;
    private final Altars altars;

    public Forge(MythicPlugin plugin, Altars altars) { this.plugin = plugin; this.altars = altars; }

    public void open(Player p, Weapon w) {
        Menu m = new Menu(w);
        m.recipe = plugin.recipe(w);
        m.inv = plugin.getServer().createInventory(m, 54, Component.text("Altar of " + w.title));
        for (int i = 0; i < 54; i++) m.inv.setItem(i, named(new ItemStack(Material.BLACK_STAINED_GLASS_PANE), " "));
        for (int i = 0; i < 9; i++) {
            m.inv.setItem(GRID[i], null);
            ItemStack need = m.recipe[i];
            m.inv.setItem(GUIDE[i], need == null ? null
                    : named(need.clone(), "Needs " + need.getAmount() + "x " + need.getType().name().toLowerCase().replace('_', ' ')));
        }
        m.inv.setItem(4, plugin.create(w));
        m.inv.setItem(BUTTON, named(new ItemStack(Material.ANVIL), "Click to forge"));
        p.openInventory(m.inv);
    }

    private ItemStack named(ItemStack item, String name) {
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name));
        item.setItemMeta(meta);
        return item;
    }

    private boolean isGrid(int slot) {
        for (int g : GRID) if (g == slot) return true;
        return false;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) { e.setCancelled(true); return; }
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= 54 || isGrid(slot)) return;
        e.setCancelled(true);
        if (slot == BUTTON && e.getWhoClicked() instanceof Player p) forge(p, m);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu
                && e.getRawSlots().stream().anyMatch(s -> s < 54 && !isGrid(s))) e.setCancelled(true);
    }

    private void forge(Player p, Menu m) {
        Weapon w = m.weapon;
        if (altars.isClaimed(w)) { p.sendMessage(w.title + " has already been claimed."); return; }
        for (int i = 0; i < 9; i++) {
            ItemStack need = m.recipe[i], has = m.inv.getItem(GRID[i]);
            boolean empty = has == null || has.getType().isAir();
            if (need == null ? !empty : empty || !has.isSimilar(need) || has.getAmount() < need.getAmount()) {
                p.sendMessage("The recipe doesn't match yet. Copy the pattern on the right.");
                return;
            }
        }
        for (int i = 0; i < 9; i++) {
            if (m.recipe[i] == null) continue;
            ItemStack has = m.inv.getItem(GRID[i]);
            has.setAmount(has.getAmount() - m.recipe[i].getAmount());
        }
        altars.claim(w);
        p.closeInventory(); // hands back any leftovers
        give(p, plugin.create(w));
        p.getWorld().strikeLightningEffect(p.getLocation());
        plugin.getServer().broadcast(Component.text(p.getName() + " has forged " + w.title + "!"));
    }

    private void give(Player p, ItemStack item) {
        p.getInventory().addItem(item).values().forEach(i -> p.getWorld().dropItem(p.getLocation(), i));
    }

    private void returnItems(Player p, Inventory inv) {
        for (int slot : GRID) {
            ItemStack item = inv.getItem(slot);
            if (item != null) { inv.setItem(slot, null); give(p, item); }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Menu && e.getPlayer() instanceof Player p) returnItems(p, e.getInventory());
    }

    /** Server shutdown/reload: give back anything still on an altar. */
    public void closeAll() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Inventory top = p.getOpenInventory().getTopInventory();
            if (top.getHolder() instanceof Menu) { returnItems(p, top); p.closeInventory(); }
        }
    }
}
