package me.mythic;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MythicPlugin extends JavaPlugin {
    private NamespacedKey key;
    private Altars altars;
    private Forge forge;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        key = new NamespacedKey(this, "weapon");
        altars = new Altars(this);
        forge = new Forge(this, altars);
        altars.forge = forge;
        getServer().getPluginManager().registerEvents(altars, this);
        getServer().getPluginManager().registerEvents(forge, this);
        getServer().getPluginManager().registerEvents(new Abilities(this), this);
        getServer().getScheduler().runTaskTimer(this, altars::refreshDisplays, 20L, 40L);
    }

    @Override
    public void onDisable() {
        if (forge != null) forge.closeAll();
        if (altars != null) altars.removeDisplays();
    }

    public int cooldown(Weapon w) {
        return getConfig().getInt("cooldowns." + w.id(), w.cooldown);
    }

    /** Recipe from config.yml; falls back to the built-in one if it has a mistake. */
    public ItemStack[] recipe(Weapon w) {
        String path = "recipes." + w.id();
        List<String> rows = getConfig().getStringList(path + ".shape");
        String slots = String.join("", rows);
        if (rows.size() != 3 || slots.length() != 9) return bad(w, "shape needs 3 rows of 3 characters");
        ItemStack[] out = new ItemStack[9];
        for (int i = 0; i < 9; i++) {
            char letter = slots.charAt(i);
            if (letter == '.') continue;
            String[] part = getConfig().getString(path + ".ingredients." + letter, "").split(":");
            Material m = Material.matchMaterial(part[0].trim());
            if (m == null || !m.isItem() || m.isAir()) return bad(w, "unknown item for letter " + letter);
            int amount = 1;
            try { if (part.length > 1) amount = Integer.parseInt(part[1].trim()); }
            catch (NumberFormatException e) { return bad(w, "bad amount for letter " + letter); }
            out[i] = new ItemStack(m, Math.max(1, Math.min(amount, m.getMaxStackSize())));
        }
        if (Arrays.stream(out).allMatch(java.util.Objects::isNull)) return bad(w, "recipe is empty");
        return out;
    }

    private ItemStack[] bad(Weapon w, String why) {
        getLogger().warning("Recipe for " + w.id() + ": " + why + ". Using the default.");
        return w.recipe;
    }

    public ItemStack create(Weapon w) {
        ItemStack item = new ItemStack(w.base);
        ItemMeta m = item.getItemMeta();
        m.displayName(Component.text(w.title, NamedTextColor.GOLD)
                .decorate(TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        m.lore(List.of(line(w.ability, NamedTextColor.AQUA),
                line("Press your swap-hands key (F) to use", NamedTextColor.GRAY),
                line("Cooldown: " + cooldown(w) + "s", NamedTextColor.DARK_GRAY)));
        m.setItemModel(new NamespacedKey("mythic", w.id()));
        m.setUnbreakable(true);
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, w.id());
        item.setItemMeta(m);
        return item;
    }

    private Component line(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    public Weapon weaponOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : Weapon.byId(id);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        // shortcuts: /altargive and /altarspawn reuse the /mythic logic below
        String name = cmd.getName().toLowerCase();
        if (!name.equals("mythic")) {
            if (args.length == 0) {
                sender.sendMessage("Usage: /" + name + " <weapon>" + (name.equals("altargive") ? " [player]" : ""));
                return true;
            }
            List<String> full = new ArrayList<>(name.equals("altargive") ? List.of("give") : List.of("altar", "place"));
            full.addAll(Arrays.asList(args));
            args = full.toArray(String[]::new);
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("list")) {
            for (Weapon w : Weapon.values()) sender.sendMessage(w.id() + " - " + w.title + ": " + w.ability);
            return true;
        }
        if (!sender.hasPermission("mythic.admin")) {
            sender.sendMessage("You don't have permission.");
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("give")) {
            Weapon w = Weapon.byId(args[1]);
            Player target = args.length >= 3 ? Bukkit.getPlayerExact(args[2])
                    : sender instanceof Player p ? p : null;
            if (w == null || target == null) sender.sendMessage("Unknown weapon or player.");
            else target.getInventory().addItem(create(w)).values()
                    .forEach(i -> target.getWorld().dropItem(target.getLocation(), i));
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("altar")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Run this in game.");
                return true;
            }
            switch (args[1].toLowerCase()) {
                case "place" -> {
                    Weapon w = args.length >= 3 ? Weapon.byId(args[2]) : null;
                    if (w == null) p.sendMessage("Usage: /mythic altar place <weapon>");
                    else altars.place(p, w);
                }
                case "remove" -> altars.removeNearest(p);
                case "list" -> altars.list(p);
                default -> p.sendMessage("Usage: /mythic altar <place|remove|list>");
            }
            return true;
        }
        sender.sendMessage("/mythic list | give <weapon> [player] | altar place <weapon> | altar remove | altar list");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> ids = Arrays.stream(Weapon.values()).map(Weapon::id).toList();
        List<String> options = new ArrayList<>();
        if (!cmd.getName().equalsIgnoreCase("mythic")) {
            if (args.length != 1) return null;
            options.addAll(ids);
        }
        else if (args.length == 1) options.addAll(List.of("list", "give", "altar"));
        else if (args.length == 2 && args[0].equalsIgnoreCase("give")) options.addAll(ids);
        else if (args.length == 2 && args[0].equalsIgnoreCase("altar")) options.addAll(List.of("place", "remove", "list"));
        else if (args.length == 3 && args[1].equalsIgnoreCase("place")) options.addAll(ids);
        else return null;
        options.removeIf(s -> !s.startsWith(args[args.length - 1].toLowerCase()));
        return options;
    }
}
