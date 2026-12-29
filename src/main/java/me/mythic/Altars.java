package me.mythic;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class Altars implements Listener {
    /** origin = centre of the floor layer; saved = the blocks that were there before. */
    private record Altar(Weapon weapon, String world, int x, int y, int z, List<String> saved) {}

    private final MythicPlugin plugin;
    Forge forge; // set by the plugin on enable
    private final File file;
    private final YamlConfiguration data;
    private final Map<String, Altar> altars = new HashMap<>();
    private final Map<String, ItemDisplay> displays = new HashMap<>();
    // {dx, dy, dz} offsets and the block at each
    private final Map<int[], Material> shape = new LinkedHashMap<>();

    public Altars(MythicPlugin plugin) {
        this.plugin = plugin;
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                Material floor = Math.abs(x) == 2 || Math.abs(z) == 2 ? Material.POLISHED_BLACKSTONE_BRICKS
                        : Material.CHISELED_POLISHED_BLACKSTONE;
                shape.put(new int[]{x, 0, z}, x == 0 && z == 0 ? Material.CRYING_OBSIDIAN : floor);
            }
        shape.put(new int[]{0, 1, 0}, Material.LODESTONE);
        for (int x : new int[]{-2, 2})
            for (int z : new int[]{-2, 2}) {
                shape.put(new int[]{x, 1, z}, Material.POLISHED_BLACKSTONE_WALL);
                shape.put(new int[]{x, 2, z}, Material.POLISHED_BLACKSTONE_WALL);
                shape.put(new int[]{x, 3, z}, Material.SOUL_LANTERN);
            }

        plugin.getDataFolder().mkdirs();
        file = new File(plugin.getDataFolder(), "altars.yml");
        data = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = data.getConfigurationSection("altars");
        if (s != null) for (String id : s.getKeys(false)) {
            ConfigurationSection a = s.getConfigurationSection(id);
            Weapon w = Weapon.byId(a.getString("weapon", ""));
            if (w != null) altars.put(id, new Altar(w, a.getString("world"), a.getInt("x"), a.getInt("y"),
                    a.getInt("z"), a.getStringList("saved")));
        }
    }

    private void save() {
        data.set("altars", null);
        altars.forEach((id, a) -> {
            String p = "altars." + id + ".";
            data.set(p + "weapon", a.weapon.id());
            data.set(p + "world", a.world);
            data.set(p + "x", a.x);
            data.set(p + "y", a.y);
            data.set(p + "z", a.z);
            data.set(p + "saved", a.saved);
        });
        try { data.save(file); }
        catch (IOException e) { plugin.getLogger().severe("Could not save altars: " + e.getMessage()); }
    }

    public void place(Player p, Weapon w) {
        Block target = p.getTargetBlockExact(10);
        if (target == null) { p.sendMessage("Look at the ground where the altar should go."); return; }
        Block origin = target.getRelative(BlockFace.UP);
        List<String> saved = new ArrayList<>();
        for (int[] o : shape.keySet()) {
            Block b = origin.getRelative(o[0], o[1], o[2]);
            if (!b.isReplaceable()) { p.sendMessage("Not enough room. You need a clear 5x4x5 space."); return; }
            saved.add(b.getBlockData().getAsString());
        }
        shape.forEach((o, m) -> origin.getRelative(o[0], o[1], o[2]).setType(m, false));
        altars.put(UUID.randomUUID().toString(), new Altar(w, origin.getWorld().getName(),
                origin.getX(), origin.getY(), origin.getZ(), saved));
        save();
        p.sendMessage("Placed the altar of " + w.title + ".");
    }

    public void removeNearest(Player p) {
        String best = null;
        double bestDist = 100; // within 10 blocks
        for (var e : altars.entrySet()) {
            Altar a = e.getValue();
            if (!a.world.equals(p.getWorld().getName())) continue;
            double d = p.getLocation().distanceSquared(new Location(p.getWorld(), a.x, a.y, a.z));
            if (d < bestDist) { bestDist = d; best = e.getKey(); }
        }
        if (best == null) { p.sendMessage("No altar within 10 blocks."); return; }
        Altar a = altars.remove(best);
        Block origin = p.getWorld().getBlockAt(a.x, a.y, a.z);
        int i = 0;
        for (int[] o : shape.keySet()) {
            if (i >= a.saved.size()) break;
            origin.getRelative(o[0], o[1], o[2]).setBlockData(Bukkit.createBlockData(a.saved.get(i++)), false);
        }
        ItemDisplay d = displays.remove(best);
        if (d != null) d.remove();
        save();
        p.sendMessage("Removed the altar of " + a.weapon.title + ".");
    }

    public void list(Player p) {
        if (altars.isEmpty()) p.sendMessage("No altars placed.");
        altars.values().forEach(a -> p.sendMessage(a.weapon.title + " @ " + a.world + " " + a.x + " " + a.y + " " + a.z));
    }

    public void refreshDisplays() {
        altars.forEach((id, a) -> {
            World w = Bukkit.getWorld(a.world);
            if (w == null || !w.isChunkLoaded(a.x >> 4, a.z >> 4)) return;
            ItemDisplay d = displays.get(id);
            if (d != null && d.isValid()) return;
            displays.put(id, w.spawn(new Location(w, a.x + 0.5, a.y + 2.7, a.z + 0.5), ItemDisplay.class, e -> {
                e.setItemStack(plugin.create(a.weapon));
                e.setBillboard(Display.Billboard.VERTICAL);
                e.setPersistent(false);
            }));
        });
    }

    public void removeDisplays() {
        displays.values().forEach(ItemDisplay::remove);
        displays.clear();
    }

    private Altar at(Block b) {
        for (Altar a : altars.values()) {
            if (!a.world.equals(b.getWorld().getName())) continue;
            int dx = b.getX() - a.x, dy = b.getY() - a.y, dz = b.getZ() - a.z;
            for (int[] o : shape.keySet()) if (o[0] == dx && o[1] == dy && o[2] == dz) return a;
        }
        return null;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        if (b.getType() != Material.LODESTONE) return;
        Altar a = at(b);
        if (a == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        forge.open(e.getPlayer(), a.weapon);
    }

    public boolean isClaimed(Weapon w) {
        return plugin.getConfig().getBoolean("one-of-each") && data.getBoolean("forged." + w.id());
    }

    public void claim(Weapon w) {
        if (plugin.getConfig().getBoolean("one-of-each")) { data.set("forged." + w.id(), true); save(); }
    }

    @EventHandler public void onBreak(BlockBreakEvent e) { if (at(e.getBlock()) != null) e.setCancelled(true); }
    @EventHandler public void onBlockBoom(BlockExplodeEvent e) { e.blockList().removeIf(b -> at(b) != null); }
    @EventHandler public void onBoom(EntityExplodeEvent e) { e.blockList().removeIf(b -> at(b) != null); }
    @EventHandler public void onMobChange(EntityChangeBlockEvent e) { if (at(e.getBlock()) != null) e.setCancelled(true); }
    @EventHandler public void onPush(BlockPistonExtendEvent e) { if (e.getBlocks().stream().anyMatch(b -> at(b) != null)) e.setCancelled(true); }
    @EventHandler public void onPull(BlockPistonRetractEvent e) { if (e.getBlocks().stream().anyMatch(b -> at(b) != null)) e.setCancelled(true); }
}
